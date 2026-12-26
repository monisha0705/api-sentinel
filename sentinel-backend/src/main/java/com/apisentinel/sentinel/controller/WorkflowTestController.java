package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.testgeneration.WorkflowTestExecutionService;
import com.apisentinel.sentinel.testgeneration.WorkflowTestScenario;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tests")
public class WorkflowTestController {

    private final WorkflowTestExecutionService workflowService;

    public WorkflowTestController(WorkflowTestExecutionService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping("/execute/workflow")
    public WorkflowTestExecutionService.WorkflowExecutionResult executeWorkflow(
            @RequestBody WorkflowTestScenario scenario) {
        return workflowService.execute(scenario);
    }
}
