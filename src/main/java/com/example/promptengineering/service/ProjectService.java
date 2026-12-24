package com.example.promptengineering.service;

import com.example.promptengineering.entity.Project;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.entity.UserFile;
import com.example.promptengineering.exception.ProjectFileNotFoundException;
import com.example.promptengineering.exception.ProjectNotFoundException;
import com.example.promptengineering.model.ScoredFragment;
import com.example.promptengineering.repository.ProjectKnowledgeRepository;
import com.example.promptengineering.repository.ProjectKnowledgeRepository.PathValue;
import com.example.promptengineering.repository.ProjectRepository;
import com.example.promptengineering.repository.UserFileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectService {

    private static final int MAX_PATH_LENGTH = 256;
    private static final int MAX_PATH_DEPTH = 12;
    private static final int MAX_VALUE_LENGTH = 20_000;
    private static final int SEARCH_LIMIT = 200;

    private final ProjectRepository projectRepository;
    private final UserFileRepository userFileRepository;
    private final ProjectKnowledgeRepository knowledgeRepository;
    private final EmbeddingService embeddingService;

    @Transactional
    public Project createProject(User user, String name) {
        Project project = new Project();
        project.setName(name);
        project.setUser(user);
        return projectRepository.save(project);
    }

    @Transactional(readOnly = true)
    public Project getProject(Long projectId, User user) {
        return projectRepository.findByIdAndUser(projectId, user)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
    }

    @Transactional(readOnly = true)
    public List<Project> getUserProjects(User user) {
        return projectRepository.findAllByUser(user);
    }

    @Transactional
    public List<UserFile> addFile(Long projectId, Long fileId, User user) {
        Project project = getProject(projectId, user);
        embeddingService.addFileToProject(project, fileId, user);
        return userFileRepository.findByProject(project);
    }

    @Transactional(readOnly = true)
    public List<UserFile> getProjectFiles(Long projectId, User user) {
        Project project = getProject(projectId, user);
        return userFileRepository.findByProject(project);
    }

    @Transactional(readOnly = true)
    public UserFile getProjectFile(Long projectId, Long fileId, User user) {
        Project project = getProject(projectId, user);
        return userFileRepository.findByIdAndProject(fileId, project)
                .orElseThrow(() -> new ProjectFileNotFoundException(fileId));
    }

    @Transactional(readOnly = true)
    public Resource getFileResource(Long projectId, Long fileId, User user)
            throws MalformedURLException {
        UserFile file = getProjectFile(projectId, fileId, user);
        return new UrlResource(Paths.get(file.getStoredPath()).toUri());
    }

    @Transactional
    public void deleteFile(Long projectId, Long fileId, User user) {
        Project project = getProject(projectId, user);
        UserFile file = userFileRepository.findByIdAndProject(fileId, project)
                .orElseThrow(() -> new ProjectFileNotFoundException(fileId));

        deleteFromDisk(file.getStoredPath());
        deleteFromDisk(file.getBase64Path());
        userFileRepository.delete(file);
    }

    private void deleteFromDisk(String path) {
        if (path == null || path.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(Paths.get(path));
        } catch (IOException e) {
            log.warn("Failed to delete file {}: {}", path, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<ScoredFragment> getSimilarFragments(Long projectId, String query, User user) {
        Project project = getProject(projectId, user);
        return embeddingService.retrieveSimilarFragments(query, project, user);
    }

    @Transactional(readOnly = true)
    public Optional<String> getKnowledge(Long projectId, String rawPath, User user) {
        Project project = getProject(projectId, user);
        String path = normalizeRequiredPath(rawPath, "get");
        return knowledgeRepository.findValue(project.getId(), path);
    }

    @Transactional
    public void setKnowledge(Long projectId, String rawPath, String value, User user) {
        Project project = getProject(projectId, user);
        String path = normalizeRequiredPath(rawPath, "set");
        if (value == null) {
            throw new IllegalArgumentException("value is required");
        }
        if (value.length() > MAX_VALUE_LENGTH) {
            throw new IllegalArgumentException(
                    "value too long (max " + MAX_VALUE_LENGTH + " chars)");
        }
        knowledgeRepository.upsert(project.getId(), path, value);
    }

    @Transactional(readOnly = true)
    public List<PathValue> listKnowledge(Long projectId, String rawPrefix, User user) {
        Project project = getProject(projectId, user);
        if (rawPrefix == null || rawPrefix.isBlank()) {
            return knowledgeRepository.findAllForProject(project.getId());
        }
        String prefix = normalizeRequiredPath(rawPrefix, "list");
        return knowledgeRepository.findSubtreeWithValues(project.getId(), prefix, 100);
    }

    @Transactional
    public int deleteKnowledge(Long projectId, String rawPath, User user) {
        Project project = getProject(projectId, user);
        String path = normalizeRequiredPath(rawPath, "delete");
        return knowledgeRepository.deleteSubtree(project.getId(), path);
    }

    @Transactional(readOnly = true)
    public List<PathValue> searchKnowledge(Long projectId, String query, User user) {
        Project project = getProject(projectId, user);
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("query is required");
        }
        return knowledgeRepository.searchByValue(project.getId(), query.trim(), SEARCH_LIMIT);
    }

    private String normalizeRequiredPath(String raw, String operation) {
        String normalized = normalizePath(raw);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    "operation '" + operation + "' requires non-empty path");
        }
        return normalized;
    }

    private String normalizePath(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        s = s.replaceAll("[^a-z0-9._-]+", "_");
        s = s.replaceAll("\\.+", ".");
        s = s.replaceAll("^[._]+|[._]+$", "");
        if (s.isEmpty()) {
            return "";
        }
        if (s.length() > MAX_PATH_LENGTH) {
            throw new IllegalArgumentException(
                    "path too long (max " + MAX_PATH_LENGTH + ")");
        }
        String[] parts = s.split("\\.");
        if (parts.length > MAX_PATH_DEPTH) {
            throw new IllegalArgumentException(
                    "path too deep (max " + MAX_PATH_DEPTH + " segments)");
        }
        for (String part : parts) {
            if (part.isEmpty()) {
                throw new IllegalArgumentException(
                        "empty path segment (consecutive dots not allowed)");
            }
        }
        return s;
    }
}