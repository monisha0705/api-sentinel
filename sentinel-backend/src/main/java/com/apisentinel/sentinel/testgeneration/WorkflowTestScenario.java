package com.apisentinel.sentinel.testgeneration;

import java.util.List;

/** Operator-defined, sequential workflow test with an observable state oracle. */
public record WorkflowTestScenario(
        String scenarioId,
        String scenarioName,
        String identity,
        String stateEndpoint,
        String stateJsonPointer,
        String expectedInitialState,
        String expectedFinalState,
        List<WorkflowStep> steps
) {
    public record WorkflowStep(
            String testId,
            String method,
            String endpoint,
            String requestBody,
            int expectedStatus,
            String description
    ) {}
}
