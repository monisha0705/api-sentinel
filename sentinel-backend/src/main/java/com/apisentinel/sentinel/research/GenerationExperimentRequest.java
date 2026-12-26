package com.apisentinel.sentinel.research;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import java.util.List;

public record GenerationExperimentRequest(String name, SecurityGraphDefinition definition,
                                          List<String> strategies, Integer repetitions,
                                          Long randomSeed) {}
