package com.apisentinel.sentinel.testgeneration;

import com.apisentinel.sentinel.repository.TestExecutionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TestExecutionHistoryService {

    private final TestExecutionRepository repository;

    public TestExecutionHistoryService(TestExecutionRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public List<TestExecutionEntity> saveRun(
            List<SecurityTestCase> testCases,
            List<TestExecutionResult> results) {
        if (testCases == null || results == null) {
            throw new IllegalArgumentException("Test cases and execution results are required");
        }
        if (testCases.stream().anyMatch(testCase -> testCase == null
                || testCase.testId() == null || testCase.testId().isBlank())
                || results.stream().anyMatch(result -> result == null
                || result.testId() == null || result.testId().isBlank())) {
            throw new IllegalArgumentException(
                    "Every history entry requires a non-null test case and test ID");
        }
        long uniqueTestIds = testCases.stream()
                .map(SecurityTestCase::testId)
                .distinct()
                .count();
        if (uniqueTestIds != testCases.size()) {
            throw new IllegalArgumentException("Test IDs must be unique within an execution run");
        }
        Set<String> caseIds = testCases.stream()
                .map(SecurityTestCase::testId)
                .collect(Collectors.toSet());
        Set<String> resultIds = results.stream()
                .map(TestExecutionResult::testId)
                .collect(Collectors.toSet());
        if (resultIds.size() != results.size() || !caseIds.equals(resultIds)) {
            throw new IllegalArgumentException(
                    "Each test case must have exactly one matching execution result");
        }
        Map<String, SecurityTestCase> casesById = testCases.stream()
                .collect(Collectors.toMap(
                        SecurityTestCase::testId,
                        Function.identity(),
                        (first, duplicate) -> first
                ));
        UUID runId = UUID.randomUUID();
        List<TestExecutionEntity> records = results.stream()
                .filter(java.util.Objects::nonNull)
                .map(result -> {
                    SecurityTestCase testCase = casesById.get(result.testId());
                    if (testCase == null) {
                        throw new IllegalArgumentException(
                                "Execution result has no matching test case: " + result.testId());
                    }
                    return new TestExecutionEntity(runId, testCase, result);
                })
                .toList();
        if (records.isEmpty()) {
            throw new IllegalArgumentException("At least one execution result is required");
        }
        return repository.saveAll(records);
    }

    @Transactional(readOnly = true)
    public List<TestExecutionEntity> getRecentExecutions() {
        return repository.findTop200ByOrderByExecutedAtDesc();
    }
}
