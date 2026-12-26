package com.apisentinel.sentinel.project;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;

public record SecurityProjectRequest(
        String name,
        String description,
        String targetBaseUrl,
        SecurityGraphDefinition graphDefinition) {}
