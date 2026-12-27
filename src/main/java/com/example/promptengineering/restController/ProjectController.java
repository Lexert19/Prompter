package com.example.promptengineering.restController;

import com.example.promptengineering.dto.CreateProjectDTO;
import com.example.promptengineering.dto.KnowledgeEntryDTO;
import com.example.promptengineering.dto.SetKnowledgeDTO;
import com.example.promptengineering.dto.UserFileDTO;
import com.example.promptengineering.entity.Project;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.entity.UserFile;
import com.example.promptengineering.exception.ProjectNotFoundException;
import com.example.promptengineering.model.ProjectResponse;
import com.example.promptengineering.model.ScoredFragment;
import com.example.promptengineering.repository.ProjectKnowledgeRepository;
import com.example.promptengineering.repository.ProjectRepository;
import com.example.promptengineering.repository.UserFileRepository;
import com.example.promptengineering.repository.UserRepository;
import com.example.promptengineering.service.EmbeddingService;
import com.example.promptengineering.service.ProjectService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping("/create")
    public ResponseEntity<ProjectResponse> createProject(@AuthenticationPrincipal User user,
                                                         @Valid @RequestBody CreateProjectDTO dto) {
        Project saved = projectService.createProject(user, dto.name());
        return ResponseEntity.ok(
                new ProjectResponse(saved.getId(), saved.getName(), new ArrayList<>()));
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> getProject(@AuthenticationPrincipal User user,
                                                      @PathVariable Long projectId) {
        Project project = projectService.getProject(projectId, user);
        List<UserFileDTO> files = projectService.getProjectFiles(projectId, user).stream()
                .map(UserFileDTO::fromEntity).toList();
        return ResponseEntity.ok(
                new ProjectResponse(project.getId(), project.getName(), files));
    }

    @GetMapping
    public ResponseEntity<List<ProjectResponse>> getUserProjects(@AuthenticationPrincipal User user) {
        List<ProjectResponse> list = projectService.getUserProjects(user).stream()
                .map(p -> new ProjectResponse(p.getId(), p.getName(), new ArrayList<>()))
                .toList();
        return ResponseEntity.ok(list);
    }

    @PostMapping("/{projectId}/files")
    public ResponseEntity<ProjectResponse> addFileToProject(@AuthenticationPrincipal User user,
                                                            @PathVariable Long projectId,
                                                            @RequestBody Map<String, Long> payload) {
        Long fileId = payload.get("fileId");
        if (fileId == null) {
            return ResponseEntity.badRequest().build();
        }
        Project project = projectService.getProject(projectId, user);
        List<UserFileDTO> files = projectService.addFile(projectId, fileId, user).stream()
                .map(UserFileDTO::fromEntity).toList();
        return ResponseEntity.ok(
                new ProjectResponse(project.getId(), project.getName(), files));
    }

    @DeleteMapping(value = "/{projectId}/files/{fileId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> deleteFileFromProject(@AuthenticationPrincipal User user,
                                                      @RequestBody(required = false) Map<String, Object> dummy,
                                                      @PathVariable Long projectId,
                                                      @PathVariable Long fileId) {
        projectService.deleteFile(projectId, fileId, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/files")
    public ResponseEntity<List<UserFileDTO>> getProjectFiles(@AuthenticationPrincipal User user,
                                                             @PathVariable Long projectId) {
        return ResponseEntity.ok(projectService.getProjectFiles(projectId, user).stream()
                .map(UserFileDTO::fromEntity).toList());
    }

    @GetMapping("/{projectId}/files/{fileId}")
    public ResponseEntity<Resource> getFile(@AuthenticationPrincipal User user,
                                            @PathVariable Long projectId,
                                            @PathVariable Long fileId)
            throws MalformedURLException {
        Resource resource = projectService.getFileResource(projectId, fileId, user);
        UserFile file = projectService.getProjectFile(projectId, fileId, user);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .body(resource);
    }

    @PutMapping("/{projectId}/knowledge")
    public ResponseEntity<Void> setKnowledge(@AuthenticationPrincipal User user,
                                             @PathVariable Long projectId,
                                             @Valid @RequestBody SetKnowledgeDTO dto) {
        projectService.setKnowledge(projectId, dto.path(), dto.value(), user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{projectId}/knowledge/entry")
    public ResponseEntity<KnowledgeEntryDTO> getKnowledge(@AuthenticationPrincipal User user,
                                                          @PathVariable Long projectId,
                                                          @RequestParam String path) {
        return projectService.getKnowledge(projectId, path, user)
                .map(value -> ResponseEntity.ok(new KnowledgeEntryDTO(path, value)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{projectId}/knowledge")
    public ResponseEntity<List<ProjectKnowledgeRepository.PathValue>> listKnowledge(@AuthenticationPrincipal User user,
                                                                                    @PathVariable Long projectId,
                                                                                    @RequestParam(required = false) String prefix) {
        return ResponseEntity.ok(projectService.listKnowledge(projectId, prefix, user));
    }

    @GetMapping("/{projectId}/knowledge/search")
    public ResponseEntity<List<ProjectKnowledgeRepository.PathValue>> searchKnowledge(@AuthenticationPrincipal User user,
                                                                                      @PathVariable Long projectId,
                                                                                      @RequestParam String query) {
        return ResponseEntity.ok(projectService.searchKnowledge(projectId, query, user));
    }

    @DeleteMapping("/{projectId}/knowledge")
    public ResponseEntity<Map<String, Integer>> deleteKnowledge(@AuthenticationPrincipal User user,
                                                                @PathVariable Long projectId,
                                                                @RequestParam String path) {
        int deleted = projectService.deleteKnowledge(projectId, path, user);
        return ResponseEntity.ok(Map.of("deleted", deleted));
    }
}