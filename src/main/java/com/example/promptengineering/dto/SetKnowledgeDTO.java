package com.example.promptengineering.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SetKnowledgeDTO(
        @NotBlank(message = "path is required")
        String path,
        @NotNull(message = "value is required")
        String value
) {
}