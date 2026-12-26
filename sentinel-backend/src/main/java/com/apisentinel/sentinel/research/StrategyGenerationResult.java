package com.apisentinel.sentinel.research;

import com.apisentinel.sentinel.testgeneration.SecurityTestCase;
import java.util.List;

public record StrategyGenerationResult(
        String strategy,
        int generatedTestCount,
        long generationTimeMillis,
        List<SecurityTestCase> testCases
) {}
