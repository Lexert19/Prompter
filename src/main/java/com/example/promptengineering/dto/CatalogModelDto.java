package com.example.promptengineering.dto;

public record CatalogModelDto(
        String id,
        String name,
        String description,
        int contextLength,
        double promptPrice,
        double completionPrice,
        String provider,
        String type
) {}