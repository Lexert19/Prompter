package com.example.promptengineering.tool;

import com.example.promptengineering.entity.User;
import com.example.promptengineering.model.ToolDefinition;
import com.example.promptengineering.service.ToolExecutor;
import com.example.promptengineering.service.ToolRegistry;
import com.example.promptengineering.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GitHubSearchTool implements ToolExecutor {

    public static final String TOOL_PROVIDER = "GITHUB";

    private static final int DEFAULT_MAX_RESULTS = 5;
    private static final int MAX_RESULTS_LIMIT = 10;
    private static final int SNIPPET_MAX_CHARS = 300;

    private static final Map<String, String> TYPE_TO_ENDPOINT = Map.of(
            "repositories", "/search/repositories",
            "code",         "/search/code",
            "issues",       "/search/issues",
            "users",        "/search/users"
    );

    private final ToolRegistry registry;
    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final UserService userService;
    private final String baseUrl;

    public GitHubSearchTool(ToolRegistry registry,
                            WebClient.Builder webClientBuilder,
                            ObjectMapper objectMapper,
                            UserService userService,
                            @Value("${tools.github.base-url:https://api.github.com}") String baseUrl) {
        this.registry = registry;
        this.objectMapper = objectMapper;
        this.userService = userService;
        this.baseUrl = baseUrl;
        this.webClient = webClientBuilder
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeader("User-Agent", "PromptEngineeringBot/1.0")
                .build();
    }

    @Override
    public String name() {
        return "github_search";
    }

    @PostConstruct
    void register() {
        registry.register(new ToolDefinition(name(),
                        "Searches GitHub. Types: repositories (default), code, issues, users. "
                                + "Returns top results with url and short description. "
                                + "Supports GitHub query syntax (e.g. 'language:java stars:>1000'). "
                                + "Code search requires a GitHub token in account settings.",
                        Map.of("type", "object", "properties",
                                Map.of(
                                        "query", Map.of("type", "string",
                                                "description", "Search query, GitHub syntax supported"),
                                        "type", Map.of("type", "string",
                                                "description", "repositories | code | issues | users",
                                                "default", "repositories"),
                                        "max_results", Map.of("type", "integer",
                                                "default", DEFAULT_MAX_RESULTS,
                                                "minimum", 1, "maximum", MAX_RESULTS_LIMIT)
                                ),
                                "required", List.of("query"))),
                this);
    }

    @Override
    public String execute(Map<String, Object> args) throws Exception {
        return execute(args, null);
    }

    @Override
    public String execute(Map<String, Object> args, User user) throws Exception {
        Object rawQuery = args.get("query");
        if (rawQuery == null || rawQuery.toString().isBlank()) {
            throw new IllegalArgumentException("github_search: missing 'query'");
        }
        String query = rawQuery.toString().trim();
        String type = normalizeType(args.get("type"));
        int max = clampMaxResults(args.get("max_results"));

        String token = resolveToken(user);
        if ("code".equals(type) && (token == null || token.isBlank())) {
            throw new IllegalStateException(
                    "github_search: code search requires a GITHUB token. "
                            + "Add your token in account settings.");
        }

        String endpoint = TYPE_TO_ENDPOINT.get(type);
        String url = UriComponentsBuilder.fromUriString(baseUrl + endpoint)
                .queryParam("q", query)
                .queryParam("per_page", max)
                .build()
                .encode()
                .toUriString();

        WebClient.RequestHeadersSpec<?> spec = webClient.get().uri(URI.create(url));
        if (token != null && !token.isBlank()) {
            spec = spec.header("Authorization", "Bearer " + token);
        }
        if ("code".equals(type)) {
            spec = spec.header("Accept", "application/vnd.github.text-match+json");
        }

        String json;
        try {
            json = spec.retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(15));
        } catch (WebClientResponseException e) {
            int code = e.getStatusCode().value();
            if (code == 403 || code == 429) {
                throw new IllegalStateException(
                        "github_search: rate limited. Add a GITHUB token in account settings "
                                + "for higher limits.");
            }
            if (code == 401) {
                throw new IllegalStateException(
                        "github_search: invalid GITHUB token. Check account settings.");
            }
            throw new IllegalStateException("github_search: HTTP " + code);
        }

        if (json == null || json.isBlank()) {
            throw new IllegalStateException("github_search: empty response from GitHub");
        }

        JsonNode root = objectMapper.readTree(json);
        List<Map<String, Object>> results = new ArrayList<>();

        switch (type) {
            case "repositories" -> {
                for (JsonNode r : root.path("items")) {
                    results.add(Map.of(
                            "name",        r.path("full_name").asText(""),
                            "url",         r.path("html_url").asText(""),
                            "description", truncate(r.path("description").asText("")),
                            "stars",       r.path("stargazers_count").asInt(0),
                            "language",    r.path("language").asText("")
                    ));
                }
            }
            case "code" -> {
                for (JsonNode r : root.path("items")) {
                    results.add(Map.of(
                            "repo", r.path("repository").path("full_name").asText(""),
                            "path", r.path("path").asText(""),
                            "url",  r.path("html_url").asText("")
                    ));
                }
            }
            case "issues" -> {
                for (JsonNode r : root.path("items")) {
                    results.add(Map.of(
                            "title",   r.path("title").asText(""),
                            "url",     r.path("html_url").asText(""),
                            "state",   r.path("state").asText(""),
                            "repo",    extractRepoFromUrl(r.path("html_url").asText("")),
                            "snippet", truncate(r.path("body").asText(""))
                    ));
                }
            }
            case "users" -> {
                for (JsonNode r : root.path("items")) {
                    results.add(Map.of(
                            "login", r.path("login").asText(""),
                            "url",   r.path("html_url").asText(""),
                            "type",  r.path("type").asText("")
                    ));
                }
            }
        }

        return objectMapper.writeValueAsString(Map.of(
                "query",   query,
                "type",    type,
                "results", results
        ));
    }

    private String resolveToken(User user) {
        if (user == null) return null;
        try {
            String token = userService.getUserKeys(user).get(TOOL_PROVIDER);
            return token == null ? null : token;
        } catch (Exception e) {
            log.debug("Could not resolve GITHUB token for user", e);
            return null;
        }
    }

    private static String normalizeType(Object raw) {
        if (raw == null) return "repositories";
        String s = raw.toString().trim().toLowerCase();
        return TYPE_TO_ENDPOINT.containsKey(s) ? s : "repositories";
    }

    private static int clampMaxResults(Object raw) {
        if (raw == null) return DEFAULT_MAX_RESULTS;
        int v;
        try {
            v = ((Number) raw).intValue();
        } catch (ClassCastException e) {
            try {
                v = Integer.parseInt(raw.toString());
            } catch (NumberFormatException ignored) {
                return DEFAULT_MAX_RESULTS;
            }
        }
        return Math.max(1, Math.min(MAX_RESULTS_LIMIT, v));
    }

    private static String truncate(String s) {
        if (s == null) return "";
        return s.length() <= SNIPPET_MAX_CHARS ? s : s.substring(0, SNIPPET_MAX_CHARS);
    }

    private static String extractRepoFromUrl(String htmlUrl) {
        try {
            String[] parts = URI.create(htmlUrl).getPath().split("/");
            if (parts.length >= 3) return parts[1] + "/" + parts[2];
        } catch (Exception ignored) {
        }
        return "";
    }
}