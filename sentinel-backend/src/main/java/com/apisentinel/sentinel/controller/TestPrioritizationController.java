package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import com.apisentinel.sentinel.testgeneration.TestCasePrioritizationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tests")
public class TestPrioritizationController {

    private final TestCasePrioritizationService prioritizationService;

    public TestPrioritizationController(
            TestCasePrioritizationService prioritizationService) {
        this.prioritizationService = prioritizationService;
    }

    @PostMapping("/prioritize")
    public List<TestCasePrioritizationService.PrioritizedTestCase> prioritize(
            @RequestBody List<SecurityTestCase> testCases) {
        return prioritizationService.prioritize(testCases);
    }
}
