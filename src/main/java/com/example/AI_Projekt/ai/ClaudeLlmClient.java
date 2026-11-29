package com.example.AI_Projekt.ai;

import com.example.AI_Projekt.config.LlmProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static com.example.AI_Projekt.rebrickable.RebrickableClient.getDuration;

@Slf4j
@Component
@RequiredArgsConstructor
public class ClaudeLlmClient implements LlmClient {

    private final RestClient llmRestClient;
    private final LlmProperties llmProperties;
    private static final Duration MAX_WAIT = Duration.ofSeconds(2);

    @Override
    public String answer(String systemPrompt, String question) {
        RequestDto requestDto = new RequestDto(llmProperties.model(), llmProperties.maxTokens(), systemPrompt,
                List.of(new MessageDto("user", question)), new OutputConfigDto(llmProperties.effort()));
        Duration backoff = llmProperties.backoff();
        for (int attempt = 1; ; attempt++) {
            try {
                ResponseDto response = llmRestClient.post()
                        .uri("/v1/messages")
                        .body(requestDto)
                        .retrieve()
                        .body(ResponseDto.class);
                return getAnswer(response);

            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                String responseBody = ex.getResponseBodyAsString();
                boolean retryable = status == 429 || status >= 500;
                if (!retryable || attempt >= llmProperties.maxAttempts()) {
                    throw new LlmException(
                            "Anthropic returned " + status + " for /v1/messages (attempt " + attempt + ")",
                            status, responseBody, ex);
                }
                Duration wait = retryAfter(ex, backoff);
                log.warn("Anthropic returned {} for /v1/messages, retrying in {} (attempt {}/{})",
                status, wait, attempt, llmProperties.maxAttempts());
                sleep(wait);
                backoff = backoff.multipliedBy(2);
            } catch (RestClientException ex) {
                throw new LlmException("Anthropic did not respond for /v1/messages", null, null, ex);
            }
        }
    }

    private static @NonNull String getAnswer(ResponseDto response) {
        if (response == null || response.content() == null || response.content().isEmpty()) {
            throw new LlmException("Anthropic returned null for /v1/messages",200,null,null);
        }
        Optional<String> found = Optional.empty();
        for (ContentDto block : response.content()) {
            if ("text".equals(block.type())) {
                String text = block.text();
                found = Optional.of(text);
                break;
            }
        }
        return found
                .orElseThrow(() -> new IllegalStateException("No text block in response"));
    }

    private Duration retryAfter(RestClientResponseException ex, Duration backoff) {
        return getDuration(ex, backoff, MAX_WAIT);
    }

        private void sleep(Duration wait) {
        try {
            Thread.sleep(wait.toMillis());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrupted while waiting to retry Anthropic", null, null,ex);
        }
    }
}

