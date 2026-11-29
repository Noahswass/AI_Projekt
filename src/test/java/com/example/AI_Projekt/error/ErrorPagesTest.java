package com.example.AI_Projekt.error;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PB-21 for pages: a browser gets the friendly error page, not JSON and not a stack trace.
 * <p>
 * This starts a real server on a random port. MockMvc cannot test this, because it stops at the
 * first answer and never makes the second, internal request to /error that produces the page.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:errorpages;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class ErrorPagesTest {

    @Autowired
    RestTestClient rest;

    @Test
    void anUnknownAddressGivesAFriendly404Page() {
        EntityExchangeResult<String> response = asBrowser(HttpMethod.GET, "/catalog/no-such-page");

        assertThat(response.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        MediaType contentType = response.getResponseHeaders().getContentType();
        assertThat(contentType).isNotNull();
        assertThat(contentType.isCompatibleWith(MediaType.TEXT_HTML)).isTrue();
        assertThat(response.getResponseBody())
                .contains("We could not find that page")
                .contains("href=\"/\"")
                .doesNotContain("Whitelabel")
                .doesNotContain("Exception")
                .doesNotContain("\tat ");
    }

    @Test
    void aFormWithoutCsrfTokenGivesAFriendly403Page() {
        EntityExchangeResult<String> response = asBrowser(HttpMethod.POST, "/register");

        assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getResponseBody())
                .contains("You are not allowed to do that")
                .doesNotContain("Exception");
    }

    /** Sends the request the way a browser would: asking for HTML, and posting an (empty) form. */
    private EntityExchangeResult<String> asBrowser(HttpMethod method, String path) {
        RestTestClient.RequestBodySpec request = rest.method(method).uri(path).accept(MediaType.TEXT_HTML);
        RestTestClient.RequestHeadersSpec<?> ready = method == HttpMethod.POST
                ? request.contentType(MediaType.APPLICATION_FORM_URLENCODED)
                         .body(new LinkedMultiValueMap<String, String>())
                : request;
        return ready.exchange().returnResult(String.class);
    }
}
