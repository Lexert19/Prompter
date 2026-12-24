package com.example.promptengineering.tool;

import com.example.promptengineering.entity.Project;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.model.ToolDefinition;
import com.example.promptengineering.repository.ProjectKnowledgeRepository;
import com.example.promptengineering.repository.ProjectKnowledgeRepository.PathValue;
import com.example.promptengineering.repository.ProjectRepository;
import com.example.promptengineering.service.ChatSession;
import com.example.promptengineering.service.ToolExecutor;
import com.example.promptengineering.service.ToolRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProjectKnowledgeTool implements ToolExecutor {

    private static final int MAX_PATH_LENGTH = 256;
    private static final int MAX_PATH_DEPTH = 12;
    private static final int MAX_VALUE_LENGTH = 20_000;
    private static final int LIST_MAX_ENTRIES = 200;
    private static final int LIST_MAX_CHARS = 60_000;

    private final ToolRegistry registry;
    private final ProjectKnowledgeRepository knowledgeRepository;
    private final ProjectRepository projectRepository;

    @Override
    public String name() {
        return "project_knowledge";
    }

    @PostConstruct
    void register() {
        registry.register(new ToolDefinition(
                        name(),
                        "Per-project persistent knowledge base attached to the current chat session's project. "
                                + "Hierarchical key-value store: keys are dot-separated paths "
                                + "(e.g. 'kroki.sprawdz_napiecie', 'klasa_communication'), values are plain text. "
                                + "Use this to save findings, steps, class notes and any durable knowledge "
                                + "that must survive across chat sessions. "
                                + "Operations: set {path, value}; get {path}; list {optional path prefix} (returns keys only); "
                                + "delete {path}; search {query}. "
                                + "Paths allow only letters, digits, '_' and '-'; dot separates segments. "
                                + "Example: set('kroki.sprawdz_napiecie', 'wszystko jest ok, nastepny krok: sprawdz_czujnik').",
                        Map.of("type", "object",
                                "properties", Map.of(
                                        "operation", Map.of(
                                                "type", "string",
                                                "description", "get | set | list | delete | search",
                                                "enum", List.of("get", "set", "list", "delete", "search")),
                                        "path", Map.of(
                                                "type", "string",
                                                "description", "Dot-separated path, e.g. 'kroki.sprawdz_napiecie'. For 'list' an optional prefix to filter keys."),
                                        "value", Map.of(
                                                "type", "string",
                                                "description", "Plain text value to store (required for 'set')."),
                                        "query", Map.of(
                                                "type", "string",
                                                "description", "Substring to search in values (required for 'search').")),
                                "required", List.of("operation"))),
                this);
    }

    @Override
    public String execute(Map<String, Object> args) {
        throw new IllegalStateException("project_knowledge requires a user context");
    }

    @Override
    public String execute(Map<String, Object> args, User user) {
        throw new IllegalStateException(
                "project_knowledge requires a session with a projectId");
    }

    @Override
    public String execute(Map<String, Object> args, User user, ChatSession session)
            throws Exception {
        if (session.getProjectId() == null) {
            throw new IllegalStateException(
                    "project_knowledge: this chat session has no project attached. "
                            + "Open a project first, then ask again.");
        }

        Project project = projectRepository
                .findByIdAndUser(session.getProjectId(), user)
                .orElseThrow(() -> new IllegalStateException(
                        "project_knowledge: project " + session.getProjectId()
                                + " not found or not owned by user"));

        String operation = str(args.get("operation"));
        if (operation == null || operation.isBlank()) {
            throw new IllegalArgumentException("project_knowledge: missing 'operation'");
        }

        return switch (operation.toLowerCase(Locale.ROOT)) {
            case "get"    -> doGet(project, args);
            case "set"    -> doSet(project, args);
            case "list"   -> doList(project, args);
            case "delete" -> doDelete(project, args);
            case "search" -> doSearch(project, args);
            default -> throw new IllegalArgumentException(
                    "project_knowledge: unknown operation '" + operation + "'");
        };
    }

    private String doGet(Project project, Map<String, Object> args) {
        String path = normalizeRequiredPath(args.get("path"), "get");
        Optional<String> value = knowledgeRepository.findValue(project.getId(), path);
        return value.map(v -> path + " = " + v).orElse("not found: " + path);
    }

    private String doSet(Project project, Map<String, Object> args) {
        String path = normalizeRequiredPath(args.get("path"), "set");
        Object rawValue = args.get("value");
        if (rawValue == null) {
            throw new IllegalArgumentException("project_knowledge: 'set' requires 'value'");
        }
        String value = rawValue.toString();
        if (value.length() > MAX_VALUE_LENGTH) {
            throw new IllegalArgumentException("project_knowledge: value too long (max "
                    + MAX_VALUE_LENGTH + " chars)");
        }
        knowledgeRepository.upsert(project.getId(), path, value);
        return "saved: " + path + " (" + value.length() + " chars)";
    }

    private String doList(Project project, Map<String, Object> args) {
        String rawPath = str(args.get("path"));
        String prefix = (rawPath == null || rawPath.isBlank()) ? null : normalizePath(rawPath);

        List<ProjectKnowledgeRepository.PathMeta> entries = knowledgeRepository.findSubtreeMeta(
                project.getId(), prefix, LIST_MAX_ENTRIES);

        if (entries.isEmpty()) {
            return prefix == null
                    ? "(empty: no knowledge stored in this project yet)"
                    : "(empty: no entries under " + prefix + ")";
        }

        StringBuilder sb = new StringBuilder();
        for (ProjectKnowledgeRepository.PathMeta e : entries) {
            sb.append(e.getPath()).append(" (").append(e.getLength()).append(" chars)\n");
        }
        return sb.toString().trim();
    }

    private String doDelete(Project project, Map<String, Object> args) {
        String path = normalizeRequiredPath(args.get("path"), "delete");
        int removed = knowledgeRepository.deleteSubtree(project.getId(), path);
        return "deleted " + removed + " entr" + (removed == 1 ? "y" : "ies")
                + " under " + path;
    }

    private String doSearch(Project project, Map<String, Object> args) {
        String query = str(args.get("query"));
        if (query == null || query.trim().length() < 3) {
            throw new IllegalArgumentException(
                    "project_knowledge: 'search' requires at least 3 characters for query");
        }
        List<PathValue> hits = knowledgeRepository.searchByValue(
                project.getId(), query.trim(), LIST_MAX_ENTRIES);
        if (hits.isEmpty()) return "(no matches for: " + query + ")";
        return formatEntries(hits);
    }

    private String formatKeysOnly(List<PathValue> entries) {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (PathValue e : entries) {
            if (count >= LIST_MAX_ENTRIES) {
                sb.append("... (truncated; showing ").append(count).append(" of ")
                        .append(entries.size()).append(" keys)\n");
                break;
            }
            int valLen = e.getValue() != null ? e.getValue().length() : 0;
            sb.append(e.getPath()).append(" (").append(valLen).append(" chars)\n");
            count++;
        }
        return sb.toString().trim();
    }

    private String formatEntries(List<PathValue> entries) {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        int chars = 0;
        for (PathValue e : entries) {
            String line = e.getPath() + " = " + e.getValue() + "\n";
            if (count >= LIST_MAX_ENTRIES || chars + line.length() > LIST_MAX_CHARS) {
                sb.append("... (truncated; showing ").append(count).append(" of ")
                        .append(entries.size()).append(" entries)\n");
                break;
            }
            sb.append(line);
            count++;
            chars += line.length();
        }
        return sb.toString().trim();
    }

    private String normalizeRequiredPath(Object raw, String operation) {
        String s = normalizePath(str(raw));
        if (s.isEmpty()) {
            throw new IllegalArgumentException(
                    "project_knowledge: '" + operation + "' requires non-empty 'path'");
        }
        return s;
    }

    private String normalizePath(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        s = s.replaceAll("[^a-z0-9._-]+", "_");
        s = s.replaceAll("\\.+", ".");
        s = s.replaceAll("^[._]+|[._]+$", "");
        if (s.isEmpty()) return "";
        if (s.length() > MAX_PATH_LENGTH) {
            throw new IllegalArgumentException(
                    "project_knowledge: path too long (max " + MAX_PATH_LENGTH + ")");
        }
        String[] parts = s.split("\\.");
        if (parts.length > MAX_PATH_DEPTH) {
            throw new IllegalArgumentException(
                    "project_knowledge: path too deep (max " + MAX_PATH_DEPTH + " segments)");
        }
        for (String p : parts) {
            if (p.isEmpty()) {
                throw new IllegalArgumentException(
                        "project_knowledge: empty path segment (consecutive dots not allowed)");
            }
        }
        return s;
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }
}