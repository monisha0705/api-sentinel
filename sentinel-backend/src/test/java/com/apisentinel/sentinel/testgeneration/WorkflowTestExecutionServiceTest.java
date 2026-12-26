package com.apisentinel.sentinel.testgeneration;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WorkflowTestExecutionServiceTest {

    @Test
    void shouldExecuteWorkflowAndVerifyExpectedFinalState() {
        HttpTestExecutionService executor = mock(HttpTestExecutionService.class);
        when(executor.execute(any(SecurityTestCase.class))).thenAnswer(invocation -> {
            SecurityTestCase test = invocation.getArgument(0);
            String body = test.testId().endsWith("INITIAL") || test.testId().endsWith("FINAL")
                    ? "{\"status\":\"PENDING\"}" : "{\"message\":\"Forbidden\"}";
            int status = test.testId().endsWith("APPROVE") ? 403 : 200;
            return new TestExecutionResult(test.testId(), test.identity(), test.endpoint(),
                    test.expectedStatus(), status, status == test.expectedStatus(), body, Instant.now());
        });
        WorkflowTestExecutionService service = new WorkflowTestExecutionService(executor);

        var result = service.execute(scenario());

        assertEquals("PENDING", result.initialState());
        assertEquals("PENDING", result.finalState());
        assertTrue(result.invariantPreserved());
        assertTrue(result.passed());
        assertEquals(3, result.steps().size());
        verify(executor, times(3)).execute(any(SecurityTestCase.class));
    }

    @Test
    void shouldFlagAcceptedForbiddenOperationAndUnexpectedFinalState() {
        HttpTestExecutionService executor = mock(HttpTestExecutionService.class);
        when(executor.execute(any(SecurityTestCase.class))).thenAnswer(invocation -> {
            SecurityTestCase test = invocation.getArgument(0);
            String body = test.testId().endsWith("FINAL")
                    ? "{\"status\":\"APPROVED\"}" : "{\"status\":\"PENDING\"}";
            int status = test.testId().endsWith("APPROVE") ? 200 : 200;
            return new TestExecutionResult(test.testId(), test.identity(), test.endpoint(),
                    test.expectedStatus(), status, status == test.expectedStatus(), body, Instant.now());
        });

        var result = new WorkflowTestExecutionService(executor).execute(scenario());

        assertFalse(result.invariantPreserved());
        assertFalse(result.passed());
    }

    @Test
    void shouldRejectWorkflowWithoutSteps() {
        HttpTestExecutionService executor = mock(HttpTestExecutionService.class);
        var invalid = new WorkflowTestScenario(
                "WF-1", "Approval", "user-a", "/api/invoices/1",
                "/status", "PENDING", "PENDING", List.of());

        assertThrows(IllegalArgumentException.class,
                () -> new WorkflowTestExecutionService(executor).execute(invalid));
        verifyNoInteractions(executor);
    }

    private WorkflowTestScenario scenario() {
        return new WorkflowTestScenario(
                "WF-1", "Unauthorized invoice approval", "user-a",
                "/api/invoices/101", "/status", "PENDING", "PENDING",
                List.of(new WorkflowTestScenario.WorkflowStep(
                        "WF-1-APPROVE", "POST", "/api/invoices/101/approve",
                        null, 403, "Customer attempts approval")));
    }
}
