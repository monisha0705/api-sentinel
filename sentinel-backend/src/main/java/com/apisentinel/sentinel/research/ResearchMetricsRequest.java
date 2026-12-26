package com.apisentinel.sentinel.research;

import java.util.List;

/** Ground-truth and predicted vulnerability labels for a reproducible evaluation set. */
public record ResearchMetricsRequest(
        List<Boolean> groundTruth,
        List<Boolean> predictions
) {}
