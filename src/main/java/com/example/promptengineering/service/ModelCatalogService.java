package com.example.promptengineering.service;

import com.example.promptengineering.dto.CatalogModelDto;
import com.example.promptengineering.dto.openrouter.OpenRouterArchitecture;
import com.example.promptengineering.dto.openrouter.OpenRouterCatalogResponse;
import com.example.promptengineering.dto.openrouter.OpenRouterModelData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
@RequiredArgsConstructor
public class ModelCatalogService {

    public static final String PROVIDER = "OPENROUTER";
    public static final String CHAT_COMPLETIONS_URL = "https://openrouter.ai/api/v1/chat/completions";

    private static final String CATALOG_URL = "https://openrouter.ai/api/v1/models";
    private static final Duration CACHE_TTL = Duration.ofMinutes(60);
    private static final double POINTS_PER_MILLION = 1_000_000.0;
    private static final double ROUNDING_FACTOR = 100.0;

    private final RestTemplate restTemplate;
    private final AtomicReference<CatalogSnapshot> snapshot = new AtomicReference<>();

    private record CatalogSnapshot(List<CatalogModelDto> models, Instant loadedAt) {
        boolean isFresh(Instant now) {
            return now.isBefore(loadedAt.plus(CACHE_TTL));
        }
    }

    public List<CatalogModelDto> catalog() {
        Instant now = Instant.now();
        CatalogSnapshot current = snapshot.get();
        if (current != null && current.isFresh(now)) {
            return current.models();
        }
        List<CatalogModelDto> models = downloadCatalog();
        snapshot.set(new CatalogSnapshot(models, now));
        return models;
    }

    public List<CatalogModelDto> search(String query) {
        String needle = normalize(query);
        return catalog().stream()
                .filter(model -> matches(model, needle))
                .toList();
    }

    public Optional<CatalogModelDto> findById(String catalogId) {
        if (catalogId == null || catalogId.isBlank()) {
            return Optional.empty();
        }
        String trimmedId = catalogId.trim();
        return catalog().stream()
                .filter(model -> model.id().equals(trimmedId))
                .findFirst();
    }

    private boolean matches(CatalogModelDto model, String needle) {
        if (needle.isEmpty()) {
            return true;
        }
        return model.id().toLowerCase(Locale.ROOT).contains(needle)
                || model.name().toLowerCase(Locale.ROOT).contains(needle)
                || model.description().toLowerCase(Locale.ROOT).contains(needle);
    }

    private String normalize(String query) {
        return query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    }

    private List<CatalogModelDto> downloadCatalog() {
        try {
            OpenRouterCatalogResponse response = restTemplate.getForObject(
                    CATALOG_URL,
                    OpenRouterCatalogResponse.class
            );

            if (response == null || response.data() == null) {
                log.warn("Model catalog returned no models");
                return List.of();
            }

            List<CatalogModelDto> models = response.data().stream()
                    .map(this::toCatalogModelDto)
                    .toList();

            log.info("Loaded {} models from the OpenRouter catalog", models.size());
            return models;
        } catch (Exception e) {
            log.error("Failed to download OpenRouter catalog: {}", e.getMessage(), e);
            return List.of();
        }
    }

    private CatalogModelDto toCatalogModelDto(OpenRouterModelData entry) {
        String promptPrice = (entry.pricing() != null) ? entry.pricing().prompt() : "0";
        String completionPrice = (entry.pricing() != null) ? entry.pricing().completion() : "0";

        return new CatalogModelDto(
                entry.id() != null ? entry.id() : "",
                shortName(entry.name() != null ? entry.name() : ""),
                entry.description() != null ? entry.description() : "",
                entry.contextLength() != null ? entry.contextLength() : 0,
                pricePerMillion(promptPrice),
                pricePerMillion(completionPrice),
                PROVIDER,
                detectModelType(entry.architecture())
        );
    }

    private String detectModelType(OpenRouterArchitecture arch) {
        if (arch != null) {
            if (arch.inputModalities() != null && arch.inputModalities().contains("image")) {
                return "vision";
            }
            if (arch.modality() != null && arch.modality().contains("image")) {
                return "vision";
            }
        }
        return "text";
    }

    private double pricePerMillion(String rawPrice) {
        if (rawPrice == null) {
            return 0.0;
        }
        try {
            BigDecimal price = new BigDecimal(rawPrice);
            if (price.signum() < 0) {
                return 0.0;
            }
            double points = price.doubleValue() * POINTS_PER_MILLION;
            return Math.round(points * ROUNDING_FACTOR) / ROUNDING_FACTOR;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private String shortName(String name) {
        int separator = name.indexOf(": ");
        return separator >= 0 ? name.substring(separator + 2) : name;
    }
}