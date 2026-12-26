package com.apisentinel.sentinel.research;

/** Confusion-matrix counts and standard binary classification metrics. */
public record ResearchMetrics(
        int truePositives,
        int falsePositives,
        int trueNegatives,
        int falseNegatives,
        double precision,
        double recall,
        double f1Score,
        double accuracy,
        double falsePositiveRate
) {}
