package com.apisentinel.sentinel.project;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import java.time.Instant;
import java.util.UUID;

public record SecurityProjectResponse(
        UUID id, String name, String description, String targetBaseUrl,
        SecurityGraphDefinition graphDefinition, Instant createdAt, Instant updatedAt) {}
