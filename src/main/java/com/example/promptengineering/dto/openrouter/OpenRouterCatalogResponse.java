package com.example.promptengineering.dto.openrouter;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenRouterCatalogResponse(
        List<OpenRouterModelData> data
) {}