package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.service.GraphPathService;
import com.apisentinel.sentinel.service.SecurityGraphService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/graph")
public class GraphPathController {
    private final SecurityGraphService graphService;
    private final GraphPathService pathService;

    public GraphPathController(SecurityGraphService graphService, GraphPathService pathService) {
        this.graphService = graphService;
        this.pathService = pathService;
    }

    public record PathSearchRequest(SecurityGraphDefinition definition, String sourceNodeId,
                                    String targetNodeId, Integer maxDepth, Integer maxPaths) {}

    @PostMapping("/paths")
    public List<GraphPathService.PathResult> findPaths(@RequestBody PathSearchRequest request) {
        if (request == null || request.definition() == null) {
            throw new IllegalArgumentException("Security graph definition is required");
        }
        return pathService.findPaths(graphService.buildGraph(request.definition()),
                request.sourceNodeId(), request.targetNodeId(),
                request.maxDepth() == null ? 5 : request.maxDepth(),
                request.maxPaths() == null ? 25 : request.maxPaths());
    }
}
