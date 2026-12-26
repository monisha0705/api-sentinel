package com.apisentinel.sentinel.testgeneration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

@Service
public class WorkflowTestExecutionService {

    private static final int MAX_WORKFLOW_STEPS = 50;
    private static final Set<String> ALLOWED_METHODS = Set.of(
            "GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");

    private final HttpTestExecutionService httpExecutor;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public WorkflowTestExecutionService(HttpTestExecutionService httpExecutor) {
        this.httpExecutor = httpExecutor;
    }

    public WorkflowExecutionResult execute(WorkflowTestScenario scenario) {
        validate(scenario);
        List<TestExecutionResult> results = new ArrayList<>();

        TestExecutionResult initialRead = httpExecutor.execute(stateReadCase(
                scenario, scenario.scenarioId() + "-INITIAL",
                scenario.expectedInitialState()));
        results.add(initialRead);
        if (initialRead.actualStatus() != 200) {
            throw new IllegalStateException(
                    "Initial workflow state could not be read; HTTP " + initialRead.actualStatus());
        }
        String initialState = readState(initialRead.responseBody(), scenario.stateJsonPointer());
        if (!scenario.expectedInitialState().equals(initialState)) {
            throw new IllegalStateException(
                    "Workflow precondition failed: expected initial state "
                            + scenario.expectedInitialState() + " but observed " + initialState);
        }

        for (WorkflowTestScenario.WorkflowStep step : scenario.steps()) {
            SecurityTestCase testCase = new SecurityTestCase(
                    step.testId(), "BUSINESS_LOGIC", scenario.identity(),
                    step.method(), step.endpoint(), scenario.scenarioId(),
                    step.description(), step.expectedStatus(), step.requestBody(),
                    "Initial state must be " + scenario.expectedInitialState(), null);
            results.add(httpExecutor.execute(testCase));
        }

        TestExecutionResult finalRead = httpExecutor.execute(stateReadCase(
                scenario, scenario.scenarioId() + "-FINAL",
                scenario.expectedFinalState()));
        results.add(finalRead);
        if (finalRead.actualStatus() != 200) {
            throw new IllegalStateException(
                    "Final workflow state could not be read; HTTP " + finalRead.actualStatus());
        }
        String finalState = readState(finalRead.responseBody(), scenario.stateJsonPointer());
        boolean invariantPreserved = scenario.expectedFinalState().equals(finalState);
        boolean allStepsPassed = results.stream().allMatch(TestExecutionResult::passed);

        return new WorkflowExecutionResult(
                scenario.scenarioId(), scenario.scenarioName(), scenario.identity(),
                initialState, finalState, scenario.expectedFinalState(),
                invariantPreserved, allStepsPassed && invariantPreserved,
                List.copyOf(results), Instant.now());
    }

    private SecurityTestCase stateReadCase(
            WorkflowTestScenario scenario, String testId, String expectedState) {
        return new SecurityTestCase(
                testId, "STATE_VERIFICATION", scenario.identity(), "GET",
                scenario.stateEndpoint(), scenario.scenarioId(),
                "Read workflow state for " + scenario.scenarioName(),
                200, null, null, expectedState);
    }

    private String readState(String responseBody, String pointer) {
        try {
            JsonNode value = objectMapper.readTree(responseBody).at(pointer);
            if (value.isMissingNode() || value.isNull()) {
                throw new IllegalStateException("Workflow state field was missing: " + pointer);
            }
            return value.asText();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not read workflow state at " + pointer, exception);
        }
    }

    private void validate(WorkflowTestScenario scenario) {
        if (scenario == null || blank(scenario.scenarioId())
                || blank(scenario.scenarioName()) || blank(scenario.identity())
                || !safeEndpoint(scenario.stateEndpoint()) || blank(scenario.stateJsonPointer())
                || !scenario.stateJsonPointer().startsWith("/")
                || blank(scenario.expectedInitialState())
                || blank(scenario.expectedFinalState())
                || scenario.steps() == null || scenario.steps().isEmpty()) {
            throw new IllegalArgumentException("Workflow scenario requires identity, state oracle, states, and at least one step");
        }
        if (scenario.steps().size() > MAX_WORKFLOW_STEPS) {
            throw new IllegalArgumentException(
                    "A workflow is limited to " + MAX_WORKFLOW_STEPS + " action steps");
        }
        if (scenario.steps().stream().anyMatch(step -> step == null
                || blank(step.testId())
                || blank(step.method())
                || !ALLOWED_METHODS.contains(step.method().toUpperCase(java.util.Locale.ROOT))
                || !safeEndpoint(step.endpoint()))) {
            throw new IllegalArgumentException(
                    "Every workflow step requires a test ID, supported HTTP method, and safe absolute API path");
        }
        Set<String> testIds = new HashSet<>();
        testIds.add(scenario.scenarioId() + "-INITIAL");
        testIds.add(scenario.scenarioId() + "-FINAL");
        for (WorkflowTestScenario.WorkflowStep step : scenario.steps()) {
            if (!testIds.add(step.testId())) {
                throw new IllegalArgumentException(
                        "Workflow step test IDs must be unique and must not use reserved state-read IDs");
            }
        }
    }

    private boolean safeEndpoint(String endpoint) {
        return endpoint != null
                && endpoint.startsWith("/")
                && !endpoint.startsWith("//")
                && !endpoint.contains("?")
                && !endpoint.contains("#")
                && !endpoint.contains("\\")
                && !endpoint.contains("{")
                && !endpoint.contains("}");
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    public record WorkflowExecutionResult(
            String scenarioId,
            String scenarioName,
            String identity,
            String initialState,
            String finalState,
            String expectedFinalState,
            boolean invariantPreserved,
            boolean passed,
            List<TestExecutionResult> steps,
            Instant executedAt
    ) {}
}
