package com.apisentinel.sentinel.research;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import java.util.List;

public record TestGenerationStrategyRequest(
        SecurityGraphDefinition definition,
        List<String> strategies
) {}
