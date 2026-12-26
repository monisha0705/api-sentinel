package com.apisentinel.sentinel.research;

import java.util.List;
import java.util.Map;

/**
 * Predictions from multiple completed strategies aligned to one reviewed
 * ground-truth scenario list. Strategy names are descriptive labels only.
 */
public record ResearchComparisonRequest(
        List<Boolean> groundTruth,
        Map<String, List<Boolean>> predictionsByStrategy
) {}
