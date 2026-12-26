package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.graph.SecurityGraph;
import com.apisentinel.sentinel.service.SecurityGraphService;
import com.apisentinel.sentinel.testgeneration.GraphGuidedTestGenerator;
import com.apisentinel.sentinel.testgeneration.RuleBasedTestGenerator;
import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Runs comparable test-generation strategies against the same explicit
 * security model. This endpoint generates tests only; it does not execute
 * requests or claim that generated cases are confirmed vulnerabilities.
 */
@RestController
@RequestMapping("/api/v1/tests")
public class StrategyTestGenerationController {

    private final SecurityGraphService graphService;
    private final RuleBasedTestGenerator ruleBasedGenerator;
    private final GraphGuidedTestGenerator graphGuidedGenerator;

    public StrategyTestGenerationController(
            SecurityGraphService graphService,
            RuleBasedTestGenerator ruleBasedGenerator,
            GraphGuidedTestGenerator graphGuidedGenerator) {
        this.graphService = graphService;
        this.ruleBasedGenerator = ruleBasedGenerator;
        this.graphGuidedGenerator = graphGuidedGenerator;
    }

    @PostMapping("/generate/strategies")
    public List<StrategyGenerationResult> generateStrategies(
            @RequestBody StrategyGenerationRequest request) {
        if (request == null || request.definition() == null) {
            throw new IllegalArgumentException("A security graph definition is required");
        }
        if (request.strategies() == null || request.strategies().isEmpty()) {
            throw new IllegalArgumentException("At least one generation strategy is required");
        }

        SecurityGraph graph = graphService.buildGraph(request.definition());
        List<StrategyGenerationResult> results = new ArrayList<>();

        for (String requested : request.strategies()) {
            if (requested == null || requested.isBlank()) {
                throw new IllegalArgumentException("Strategy names must not be blank");
            }
            String strategy = requested.trim().toUpperCase(Locale.ROOT);
            long started = System.nanoTime();
            List<SecurityTestCase> cases = switch (strategy) {
                case "RULE_BASED" -> ruleBasedGenerator.generate(request.definition());
                case "GRAPH_GUIDED" -> graphGuidedGenerator.generateTests(graph);
                case "HYBRID" -> hybrid(
                        ruleBasedGenerator.generate(request.definition()),
                        graphGuidedGenerator.generateTests(graph));
                default -> throw new IllegalArgumentException(
                        "Unsupported strategy '" + requested
                                + "'. Supported strategies: RULE_BASED, GRAPH_GUIDED, HYBRID");
            };
            long elapsedMillis = (System.nanoTime() - started) / 1_000_000L;
            results.add(new StrategyGenerationResult(
                    strategy, cases.size(), elapsedMillis, cases));
        }
        return results;
    }

    private List<SecurityTestCase> hybrid(
            List<SecurityTestCase> ruleBased,
            List<SecurityTestCase> graphGuided) {
        Map<String, SecurityTestCase> unique = new LinkedHashMap<>();
        ruleBased.forEach(test -> unique.putIfAbsent(semanticKey(test), test));
        graphGuided.forEach(test -> unique.putIfAbsent(semanticKey(test), test));
        return List.copyOf(unique.values());
    }

    private String semanticKey(SecurityTestCase test) {
        return String.join("|",
                String.valueOf(test.testType()),
                String.valueOf(test.identity()),
                String.valueOf(test.method()),
                String.valueOf(test.endpoint()),
                String.valueOf(test.targetResource()));

    }

    public record StrategyGenerationRequest(
            SecurityGraphDefinition definition,
            List<String> strategies) {}

    public record StrategyGenerationResult(
            String strategy,
            int generatedTestCount,
            long generationTimeMs,
            List<SecurityTestCase> testCases) {}
}
