package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import com.apisentinel.sentinel.testgeneration.TestExecutionHistoryService;
import com.apisentinel.sentinel.testgeneration.TestExecutionResult;
import com.apisentinel.sentinel.testgeneration.WorkflowTestExecutionService;
import com.apisentinel.sentinel.testgeneration.WorkflowTestScenario;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tests")
public class WorkflowTestController {

    private final WorkflowTestExecutionService workflowService;
    private final TestExecutionHistoryService historyService;

    public WorkflowTestController(
            WorkflowTestExecutionService workflowService,
            TestExecutionHistoryService historyService) {
        this.workflowService = workflowService;
        this.historyService = historyService;
    }

    @PostMapping("/execute/workflow")
    public WorkflowTestExecutionService.WorkflowExecutionResult executeWorkflow(
            @RequestBody WorkflowTestScenario scenario) {
        WorkflowTestExecutionService.WorkflowExecutionResult result =
                workflowService.execute(scenario);

        // Persist action requests and the initial/final state-oracle reads as
        // one run so the history view represents the complete workflow.
        List<SecurityTestCase> testCases = result.steps().stream()
                .map(step -> toHistoryCase(scenario, step))
                .toList();
        historyService.saveRun(testCases, result.steps());
        return result;
    }

    private SecurityTestCase toHistoryCase(
            WorkflowTestScenario scenario,
            TestExecutionResult result) {
        WorkflowTestScenario.WorkflowStep action = scenario.steps().stream()
                .filter(step -> step.testId().equals(result.testId()))
                .findFirst()
                .orElse(null);

        boolean stateRead = action == null;
        return new SecurityTestCase(
                result.testId(),
                stateRead ? "STATE_VERIFICATION" : "BUSINESS_LOGIC",
                scenario.identity(),
                stateRead ? "GET" : action.method(),
                result.endpoint(),
                scenario.scenarioId(),
                stateRead
                        ? "Workflow "
                                + (result.testId().endsWith("-INITIAL") ? "initial" : "final")
                                + " state verification: " + scenario.scenarioName()
                        : action.description(),
                result.expectedStatus(),
                stateRead ? null : action.requestBody(),
                "Workflow scenario: " + scenario.scenarioId(),
                stateRead
                        ? (result.testId().endsWith("-INITIAL")
                                ? scenario.expectedInitialState()
                                : scenario.expectedFinalState())
                        : null);
    }
}
