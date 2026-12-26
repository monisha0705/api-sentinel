package com.apisentinel.sentinel.research;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/**
 * Computes deterministic metrics for a labelled benchmark. Each position in
 * groundTruth and predictions represents the same test scenario.
 */
@Service
public class ResearchMetricsService {

    public ResearchMetrics evaluate(List<Boolean> groundTruth, List<Boolean> predictions) {
        if (groundTruth == null || predictions == null || groundTruth.isEmpty()) {
            throw new IllegalArgumentException("Ground-truth and prediction labels must not be empty");
        }
        if (groundTruth.size() != predictions.size()) {
            throw new IllegalArgumentException("Ground-truth and prediction lists must have equal length");
        }
        if (groundTruth.stream().anyMatch(value -> value == null)
                || predictions.stream().anyMatch(value -> value == null)) {
            throw new IllegalArgumentException("Labels must not contain null values");
        }

        int tp = 0, fp = 0, tn = 0, fn = 0;
        for (int i = 0; i < groundTruth.size(); i++) {
            boolean actual = groundTruth.get(i);
            boolean predicted = predictions.get(i);
            if (actual && predicted) tp++;
            else if (!actual && predicted) fp++;
            else if (!actual) tn++;
            else fn++;
        }

        double precision = ratio(tp, tp + fp);
        double recall = ratio(tp, tp + fn);
        double f1 = precision + recall == 0.0
                ? 0.0
                : 2.0 * precision * recall / (precision + recall);
        double accuracy = ratio(tp + tn, groundTruth.size());
        double falsePositiveRate = ratio(fp, fp + tn);

        return new ResearchMetrics(tp, fp, tn, fn,
                precision, recall, f1, accuracy, falsePositiveRate);
    }


    /**
     * Calculates metrics for multiple prediction strategies against the same
     * reviewed ground-truth labels. It does not run or label experiments.
     */
    public Map<String, ResearchMetrics> compare(
            List<Boolean> groundTruth,
            Map<String, List<Boolean>> predictionsByStrategy) {
        if (predictionsByStrategy == null || predictionsByStrategy.isEmpty()) {
            throw new IllegalArgumentException("At least one strategy prediction set is required");
        }
        Map<String, ResearchMetrics> results = new LinkedHashMap<>();
        predictionsByStrategy.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    if (entry.getKey() == null || entry.getKey().isBlank()) {
                        throw new IllegalArgumentException("Strategy names must not be blank");
                    }
                    results.put(entry.getKey(),
                            evaluate(groundTruth, entry.getValue()));
                });
        return results;
    }

    private double ratio(int numerator, int denominator) {
        return denominator == 0 ? 0.0 : (double) numerator / denominator;
    }
}
