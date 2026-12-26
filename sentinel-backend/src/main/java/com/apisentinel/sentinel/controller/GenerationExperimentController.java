package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.research.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/research/experiments")
public class GenerationExperimentController {
    private final GenerationExperimentService service;
    public GenerationExperimentController(GenerationExperimentService service) { this.service=service; }

    @PostMapping("/generation")
    @ResponseStatus(HttpStatus.CREATED)
    public GenerationExperimentResult run(@RequestBody GenerationExperimentRequest request) {
        return service.run(request);
    }
    @GetMapping
    public List<GenerationExperimentResult> list() { return service.list(); }
    @GetMapping("/{id}")
    public GenerationExperimentResult get(@PathVariable UUID id) { return service.get(id); }
}
