package com.example.promptengineering.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "project_knowledge")
public class ProjectKnowledge {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    @Column(columnDefinition = "ltree", nullable = false)
    private String path;

    @Column(columnDefinition = "text", nullable = false)
    private String value;

    private Instant createdAt;
    private Instant updatedAt;
}