package com.example.promptengineering.dto.openrouter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenRouterModelData(
        String id,
        String name,
        String description,
        @JsonProperty("context_length") Integer contextLength,
        OpenRouterPricing pricing,
        OpenRouterArchitecture architecture
) {}