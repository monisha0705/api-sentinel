package com.apisentinel.sentinel.project;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects")
public class SecurityProjectController {
    private final SecurityProjectService service;
    public SecurityProjectController(SecurityProjectService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SecurityProjectResponse create(@RequestBody SecurityProjectRequest request) {
        return service.create(request);
    }
    @GetMapping
    public List<SecurityProjectResponse> list() { return service.list(); }
    @GetMapping("/{id}")
    public SecurityProjectResponse get(@PathVariable UUID id) { return service.get(id); }
    @PutMapping("/{id}")
    public SecurityProjectResponse update(@PathVariable UUID id,
                                          @RequestBody SecurityProjectRequest request) {
        return service.update(id, request);
    }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) { service.delete(id); }
}
