package com.apisentinel.sentinel.project;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "security_projects")
public class SecurityProjectEntity {
    @Id
    @GeneratedValue
    private UUID id;
    @Column(nullable = false, length = 120)
    private String name;
    @Column(length = 1000)
    private String description;
    @Column(name = "target_base_url", length = 2048)
    private String targetBaseUrl;
    @Column(name = "graph_definition", nullable = false, columnDefinition = "TEXT")
    private String graphDefinition;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SecurityProjectEntity() {}
    public SecurityProjectEntity(String name, String description, String targetBaseUrl,
                                 String graphDefinition, Instant now) {
        this.name = name; this.description = description; this.targetBaseUrl = targetBaseUrl;
        this.graphDefinition = graphDefinition; this.createdAt = now; this.updatedAt = now;
    }
    public void update(String name, String description, String targetBaseUrl,
                       String graphDefinition, Instant now) {
        this.name = name; this.description = description; this.targetBaseUrl = targetBaseUrl;
        this.graphDefinition = graphDefinition; this.updatedAt = now;
    }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getTargetBaseUrl() { return targetBaseUrl; }
    public String getGraphDefinition() { return graphDefinition; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
