package com.example.promptengineering.dto.openrouter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenRouterArchitecture(
        String modality,
        @JsonProperty("input_modalities") List<String> inputModalities
) {}