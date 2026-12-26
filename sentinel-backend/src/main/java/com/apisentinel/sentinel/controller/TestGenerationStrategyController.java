package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.research.StrategyGenerationResult;
import com.apisentinel.sentinel.finding.FindingDetectionService;
import com.apisentinel.sentinel.finding.FindingPersistenceService;
import com.apisentinel.sentinel.finding.SecurityFinding;
import com.apisentinel.sentinel.research.TestGenerationStrategyRequest;
import com.apisentinel.sentinel.research.TestGenerationStrategyService;
import com.apisentinel.sentinel.testgeneration.HttpTestExecutionService;
import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import com.apisentinel.sentinel.testgeneration.TestExecutionHistoryService;
import com.apisentinel.sentinel.testgeneration.TestExecutionResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/tests")
public class TestGenerationStrategyController {

    private static final int MAX_STRATEGY_EXECUTION_REQUESTS = 100;

    private final TestGenerationStrategyService strategyService;
    private final HttpTestExecutionService executionService;
    private final TestExecutionHistoryService historyService;
    private final FindingDetectionService findingDetectionService;
    private final FindingPersistenceService findingPersistenceService;

    public TestGenerationStrategyController(
            TestGenerationStrategyService strategyService,
            HttpTestExecutionService executionService,
            TestExecutionHistoryService historyService,
            FindingDetectionService findingDetectionService,
            FindingPersistenceService findingPersistenceService) {
        this.strategyService = strategyService;
        this.executionService = executionService;
        this.historyService = historyService;
        this.findingDetectionService = findingDetectionService;
        this.findingPersistenceService = findingPersistenceService;
    }

    @PostMapping("/generate/strategies")
    public List<StrategyGenerationResult> generateStrategies(
            @RequestBody TestGenerationStrategyRequest request) {
        return strategyService.generate(request);
    }

    /**
     * Explicitly executes every generated strategy set against the configured,
     * allowlisted target. Each strategy is persisted as a separate history run.
     * Callers must review the target and generated state-changing operations
     * before invoking this endpoint.
     */
    @PostMapping("/execute/strategies")
    public List<StrategyExecutionResult> executeStrategies(
            @RequestBody TestGenerationStrategyRequest request) {
        List<StrategyGenerationResult> generated = strategyService.generate(request);
        int totalRequests = generated.stream()
                .mapToInt(StrategyGenerationResult::generatedTestCount)
                .sum();
        if (totalRequests > MAX_STRATEGY_EXECUTION_REQUESTS) {
            throw new IllegalArgumentException(
                    "Strategy execution is limited to " + MAX_STRATEGY_EXECUTION_REQUESTS
                            + " generated requests per invocation; split the model or strategy set");
        }
        return generated.stream().map(strategy -> {
            List<SecurityTestCase> testCases = strategy.testCases();
            long executionStarted = System.nanoTime();
            List<TestExecutionResult> results = testCases.stream()
                    .map(this::executeSafely)
                    .toList();
            long executionTimeMillis = (System.nanoTime() - executionStarted) / 1_000_000L;
            if (!results.isEmpty()) {
                historyService.saveRun(testCases, results);
            }
            List<SecurityFinding> findings =
                    findingDetectionService.detectFindings(testCases, results);
            findingPersistenceService.saveFindings(findings);
            long passed = results.stream().filter(TestExecutionResult::passed).count();
            return new StrategyExecutionResult(
                    strategy.strategy(),
                    strategy.generatedTestCount(),
                    strategy.generationTimeMillis(),
                    executionTimeMillis,
                    results.size(),
                    passed,
                    results,
                    findings);
        }).toList();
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

    public record StrategyExecutionResult(
            String strategy,
            int generatedTestCount,
            long generationTimeMillis,
            long executionTimeMillis,
            int executedTestCount,
            long passedTestCount,
            List<TestExecutionResult> executionResults,
            List<SecurityFinding> findings) {}
}
