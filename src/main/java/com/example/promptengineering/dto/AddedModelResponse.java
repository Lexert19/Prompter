package com.example.promptengineering.dto;

public record AddedModelResponse(
        Long id,
        String name,
        String displayName,
        String provider,
        String url,
        Double pointsPerInput,
        Double pointsPerOutput,
        String type
) {}