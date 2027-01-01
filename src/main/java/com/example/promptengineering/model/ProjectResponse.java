package com.example.promptengineering.model;

import com.example.promptengineering.dto.UserFileDTO;
import com.example.promptengineering.entity.Project;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Setter
@Getter
public class ProjectResponse {
    private Long id;
    private UUID uuid;
    private String name;
    private List<UserFileDTO> files;

    public ProjectResponse(Project project, List<UserFileDTO> files) {
        this.id = project.getId();
        this.uuid = project.getUuid();
        this.name = project.getName();
        this.files = (files != null) ? files : new ArrayList<>();
    }
}
