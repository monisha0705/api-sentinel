package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.research.StrategyGenerationResult;
import com.apisentinel.sentinel.research.TestGenerationStrategyRequest;
import com.apisentinel.sentinel.research.TestGenerationStrategyService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tests")
public class TestGenerationStrategyController {

    private final TestGenerationStrategyService strategyService;

    public TestGenerationStrategyController(TestGenerationStrategyService strategyService) {
        this.strategyService = strategyService;
    }

    @PostMapping("/generate/strategies")
    public List<StrategyGenerationResult> generateStrategies(
            @RequestBody TestGenerationStrategyRequest request) {
        return strategyService.generate(request);
    }
}
