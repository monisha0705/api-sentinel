package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import com.apisentinel.sentinel.testgeneration.TestExecutionHistoryService;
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

        // Keep generic workflow steps in the same persisted execution history
        // as generated HTTP tests, including the initial/final state-oracle reads.
        List<SecurityTestCase> testCases = result.steps().stream()
                .map(step -> new SecurityTestCase(
                        step.testId(),
                        step.testId().endsWith("-INITIAL")
                                || step.testId().endsWith("-FINAL")
                                ? "STATE_VERIFICATION" : "BUSINESS_LOGIC",
                        result.identity(),
                        "GET".equalsIgnoreCase(step.testId()) ? "GET" : inferMethod(scenario, step.testId()),
                        step.endpoint(),
                        scenario.scenarioId(),
                        "Workflow execution: " + scenario.scenarioName(),
                        step.expectedStatus()))
                .toList();
        historyService.saveRun(testCases, result.steps());
        return result;
    }

    private String inferMethod(WorkflowTestScenario scenario, String testId) {
        return scenario.steps().stream()
                .filter(step -> step.testId().equals(testId))
                .map(WorkflowTestScenario.WorkflowStep::method)
                .findFirst()
                .orElse("GET");
    }
}
