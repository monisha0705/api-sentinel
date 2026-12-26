package com.apisentinel.sentinel.research;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record GenerationExperimentResult(UUID experimentId, String name, int repetitions,
                                         long randomSeed, Instant createdAt,
                                         Map<String, StrategyStatistics> strategies,
                                         List<TrialResult> trials) {
    public record StrategyStatistics(int totalGeneratedTests, double meanGeneratedTests,
                                     double meanGenerationTimeMillis,
                                     double standardDeviationGenerationTimeMillis,
                                     double minimumGenerationTimeMillis,
                                     double maximumGenerationTimeMillis) {}
    public record TrialResult(int repetition, int executionOrder, String strategy,
                              int generatedTestCount, double generationTimeMillis) {}
}
