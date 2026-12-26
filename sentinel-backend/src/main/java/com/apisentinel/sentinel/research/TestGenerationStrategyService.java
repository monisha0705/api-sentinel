package com.apisentinel.sentinel.research;

import com.apisentinel.sentinel.graph.SecurityGraph;
import com.apisentinel.sentinel.service.SecurityGraphService;
import com.apisentinel.sentinel.testgeneration.GraphGuidedTestGenerator;
import com.apisentinel.sentinel.testgeneration.RuleBasedTestGenerator;
import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

@Service
public class TestGenerationStrategyService {

    private final SecurityGraphService graphService;
    private final GraphGuidedTestGenerator graphGenerator;
    private final RuleBasedTestGenerator ruleGenerator;

    public TestGenerationStrategyService(
            SecurityGraphService graphService,
            GraphGuidedTestGenerator graphGenerator,
            RuleBasedTestGenerator ruleGenerator) {
        this.graphService = graphService;
        this.graphGenerator = graphGenerator;
        this.ruleGenerator = ruleGenerator;
    }

    public List<StrategyGenerationResult> generate(TestGenerationStrategyRequest request) {
        if (request == null || request.definition() == null
                || request.strategies() == null || request.strategies().isEmpty()) {
            throw new IllegalArgumentException("A security graph definition and at least one strategy are required");
        }
        List<String> normalizedStrategies = new ArrayList<>();
        Set<String> seenStrategies = new HashSet<>();
        for (String raw : request.strategies()) {
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException("Strategy names must not be blank");
            }
            String strategy = raw.trim().toUpperCase(Locale.ROOT);
            if (!Set.of("RULE_BASED", "GRAPH_GUIDED", "HYBRID").contains(strategy)) {
                throw new IllegalArgumentException("Unsupported generation strategy: " + strategy);
            }
            if (!seenStrategies.add(strategy)) {
                throw new IllegalArgumentException("Duplicate generation strategy: " + strategy);
            }
            normalizedStrategies.add(strategy);
        }

        SecurityGraph graph = graphService.buildGraph(request.definition());
        List<StrategyGenerationResult> results = new ArrayList<>();
        for (String strategy : normalizedStrategies) {
            long start = System.nanoTime();
            List<SecurityTestCase> tests = switch (strategy) {
                case "RULE_BASED" -> ruleGenerator.generate(request.definition());
                case "GRAPH_GUIDED" -> graphGenerator.generateTests(graph);
                case "HYBRID" -> hybrid(
                        ruleGenerator.generate(request.definition()),
                        graphGenerator.generateTests(graph));
                default -> throw new IllegalArgumentException("Unsupported generation strategy: " + strategy);
            };
            Set<String> generatedIds = new HashSet<>();
            for (SecurityTestCase test : tests) {
                if (test == null || test.testId() == null || test.testId().isBlank()) {
                    throw new IllegalStateException(
                            strategy + " generator produced a test without a valid ID");
                }
                if (!generatedIds.add(test.testId())) {
                    throw new IllegalStateException(
                            strategy + " generator produced duplicate test ID: " + test.testId());
                }
            }
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            results.add(new StrategyGenerationResult(
                    strategy, tests.size(), elapsed, List.copyOf(tests)));
        }
        return List.copyOf(results);
    }

    private List<SecurityTestCase> hybrid(
            List<SecurityTestCase> ruleTests,
            List<SecurityTestCase> graphTests) {
        Map<TestCaseKey, SecurityTestCase> unique = new LinkedHashMap<>();
        ruleTests.forEach(test -> unique.putIfAbsent(semanticKey(test), test));
        graphTests.forEach(test -> unique.putIfAbsent(semanticKey(test), test));
        return List.copyOf(unique.values());
    }

    private TestCaseKey semanticKey(SecurityTestCase test) {
        return new TestCaseKey(
                test.testType(), test.identity(), test.method(),
                test.endpoint(), test.targetResource());
    }

    private record TestCaseKey(
            String testType,
            String identity,
            String method,
            String endpoint,
            String targetResource) {}
}
