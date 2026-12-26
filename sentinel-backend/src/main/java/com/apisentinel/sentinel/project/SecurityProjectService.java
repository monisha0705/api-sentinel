package com.apisentinel.sentinel.project;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.service.SecurityGraphService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SecurityProjectService {
    private final SecurityProjectRepository repository;
    private final SecurityGraphService graphService;
    private final ObjectMapper mapper;

    public SecurityProjectService(SecurityProjectRepository repository,
                                  SecurityGraphService graphService, ObjectMapper mapper) {
        this.repository = repository; this.graphService = graphService; this.mapper = mapper;
    }

    @Transactional
    public SecurityProjectResponse create(SecurityProjectRequest request) {
        validate(request);
        SecurityProjectEntity entity = new SecurityProjectEntity(
                request.name().trim(), clean(request.description()), clean(request.targetBaseUrl()),
                serialize(request.graphDefinition()), Instant.now());
        return response(repository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<SecurityProjectResponse> list() {
        return repository.findAllByOrderByUpdatedAtDesc().stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public SecurityProjectResponse get(UUID id) {
        return response(find(id));
    }

    @Transactional
    public SecurityProjectResponse update(UUID id, SecurityProjectRequest request) {
        validate(request);
        SecurityProjectEntity entity = find(id);
        entity.update(request.name().trim(), clean(request.description()),
                clean(request.targetBaseUrl()), serialize(request.graphDefinition()), Instant.now());
        return response(repository.save(entity));
    }

    @Transactional
    public void delete(UUID id) {
        repository.delete(find(id));
    }

    private void validate(SecurityProjectRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()
                || request.name().trim().length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Project name is required and must be at most 120 characters");
        }
        if (request.description() != null && request.description().length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description is too long");
        }
        String target = clean(request.targetBaseUrl());
        if (target != null) {
            try {
                URI uri = URI.create(target);
                if (uri.getHost() == null || uri.getUserInfo() != null
                        || uri.getQuery() != null || uri.getFragment() != null
                        || !("http".equalsIgnoreCase(uri.getScheme())
                        || "https".equalsIgnoreCase(uri.getScheme()))) {
                    throw new IllegalArgumentException();
                }
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Target must be an HTTP(S) base URL without credentials, query, or fragment");
            }
        }
        if (request.graphDefinition() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Graph definition is required");
        }
        graphService.buildGraph(request.graphDefinition());
    }

    private SecurityProjectEntity find(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found"));
    }

    private String serialize(SecurityGraphDefinition definition) {
        try { return mapper.writeValueAsString(definition); }
        catch (JsonProcessingException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Graph definition cannot be serialized");
        }
    }

    private SecurityProjectResponse response(SecurityProjectEntity entity) {
        try {
            return new SecurityProjectResponse(entity.getId(), entity.getName(),
                    entity.getDescription(), entity.getTargetBaseUrl(),
                    mapper.readValue(entity.getGraphDefinition(), SecurityGraphDefinition.class),
                    entity.getCreatedAt(), entity.getUpdatedAt());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored project graph definition is invalid", ex);
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
