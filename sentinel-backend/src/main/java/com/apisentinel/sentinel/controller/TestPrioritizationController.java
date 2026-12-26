package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.service.SecurityGraphService;
import com.apisentinel.sentinel.testgeneration.TestCasePrioritizationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tests")
public class TestPrioritizationController {

    private final TestCasePrioritizationService prioritizationService;
    private final SecurityGraphService graphService;

    public TestPrioritizationController(
            TestCasePrioritizationService prioritizationService,
            SecurityGraphService graphService) {
        this.prioritizationService = prioritizationService;
        this.graphService = graphService;
    }

    public record GraphPrioritizationRequest(
            List<SecurityTestCase> testCases, SecurityGraphDefinition definition) {}

    @PostMapping("/prioritize/graph")
    public List<TestCasePrioritizationService.GraphPrioritizedTestCase> prioritizeWithGraph(
            @RequestBody GraphPrioritizationRequest request) {
        if (request == null || request.definition() == null) {
            throw new IllegalArgumentException("Security graph definition is required");
        }
        return prioritizationService.prioritizeWithGraph(
                request.testCases(), graphService.buildGraph(request.definition()));
    }

    @PostMapping("/prioritize")
    public List<TestCasePrioritizationService.PrioritizedTestCase> prioritize(
            @RequestBody List<SecurityTestCase> testCases) {
        return prioritizationService.prioritize(testCases);
    }
}
