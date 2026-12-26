
package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.dto.EndpointSummary;
import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.graph.SecurityGraph;
import com.apisentinel.sentinel.service.SecurityGraphService;
import com.apisentinel.sentinel.testgeneration.GraphGuidedTestGenerator;
import com.apisentinel.sentinel.testgeneration.HttpTestExecutionService;
import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import com.apisentinel.sentinel.testgeneration.StatefulPaymentTestExecutionService;
import com.apisentinel.sentinel.testgeneration.TestExecutionResult;
import com.apisentinel.sentinel.testgeneration.TestExecutionEntity;
import com.apisentinel.sentinel.testgeneration.TestExecutionHistoryService;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/tests")
public class TestGenerationController {

    private static final int MAX_EXECUTION_TEST_CASES = 100;
    private static final java.util.Set<String> ALLOWED_METHODS = java.util.Set.of(
            "GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");

    private final SecurityGraphService graphService;
    private final GraphGuidedTestGenerator testGenerator;
    private final HttpTestExecutionService executionService;
    private final StatefulPaymentTestExecutionService statefulExecutionService;
    private final TestExecutionHistoryService historyService;

    public TestGenerationController(
            SecurityGraphService graphService,
            GraphGuidedTestGenerator testGenerator,
            HttpTestExecutionService executionService,
            StatefulPaymentTestExecutionService statefulExecutionService,
            TestExecutionHistoryService historyService) {
        this.graphService = graphService;
        this.testGenerator = testGenerator;
        this.executionService = executionService;
        this.statefulExecutionService = statefulExecutionService;
        this.historyService = historyService;
    }

    @PostMapping("/generate")
    public List<SecurityTestCase> generateTests(
            @RequestBody List<EndpointSummary> endpoints) {

        SecurityGraph graph = graphService.buildBenchmarkGraph(endpoints);

        return testGenerator.generateTests(graph);
    }

    /**
     * Generate BOLA/BFLA tests from a caller-supplied security graph model.
     * The target API still requires separately configured credentials and
     * explicit authorization before execution.
     */
    @PostMapping("/generate/configurable")
    public List<SecurityTestCase> generateConfigurableTests(
            @RequestBody SecurityGraphDefinition definition) {
        SecurityGraph graph = graphService.buildGraph(definition);
        return testGenerator.generateTests(graph);
    }

    @PostMapping("/execute")
    public List<TestExecutionResult> executeTests(
            @RequestBody List<SecurityTestCase> testCases) {
        if (testCases == null || testCases.isEmpty()
                || testCases.stream().anyMatch(testCase -> testCase == null
                || testCase.testId() == null || testCase.testId().isBlank()
                || testCase.identity() == null || testCase.identity().isBlank()
                || testCase.method() == null
                || !ALLOWED_METHODS.contains(testCase.method().toUpperCase(java.util.Locale.ROOT))
                || testCase.endpoint() == null
                || !testCase.endpoint().startsWith("/")
                || testCase.endpoint().startsWith("//")
                || testCase.endpoint().contains("?")
                || testCase.endpoint().contains("#")
                || testCase.endpoint().contains("\\")
                || testCase.endpoint().contains("{")
                || testCase.endpoint().contains("}"))) {
            throw new IllegalArgumentException(
                    "Every test case requires a test ID, identity, supported HTTP method, and safe absolute API path");
        }
        if (testCases.size() > MAX_EXECUTION_TEST_CASES) {
            throw new IllegalArgumentException(
                    "A test execution batch is limited to " + MAX_EXECUTION_TEST_CASES + " cases");
        }
        long uniqueIds = testCases.stream()
                .map(SecurityTestCase::testId)
                .distinct()
                .count();
        if (uniqueIds != testCases.size()) {
            throw new IllegalArgumentException("Test IDs must be unique within an execution batch");
        }

        List<TestExecutionResult> results = testCases.stream()
                .map(this::executeSafely)
                .toList();
        historyService.saveRun(testCases, results);
        return results;
    }

    private TestExecutionResult executeSafely(SecurityTestCase testCase) {
        try {
            return executionService.execute(testCase);
        } catch (IllegalStateException exception) {
            if (exception.getMessage() == null
                    || !exception.getMessage().startsWith("Failed to execute test ")) {
                throw exception;
            }
            return new TestExecutionResult(
                    testCase.testId(),
                    testCase.identity(),
                    testCase.endpoint(),
                    testCase.expectedStatus(),
                    0,
                    false,
                    "Execution failed before an HTTP response was received.",
                    Instant.now());
        }
    }

    @GetMapping("/history")
    public List<TestExecutionEntity> getExecutionHistory() {
        return historyService.getRecentExecutions();
    }

    @PostMapping("/execute/stateful")
    public StatefulPaymentTestExecutionService.StatefulTestExecutionResult
    executeStatefulScenario() {

        return statefulExecutionService
                .executeUnauthorizedApprovalScenario();
    }
}
