package com.example.AI_Projekt.ai;


import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RequestDto(String model, int maxTokens, String system, List<MessageDto> messages, OutputConfigDto outputConfig) {}
