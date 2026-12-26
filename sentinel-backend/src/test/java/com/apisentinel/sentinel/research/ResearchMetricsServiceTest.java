package com.apisentinel.sentinel.research;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResearchMetricsServiceTest {

    private final ResearchMetricsService service = new ResearchMetricsService();

    @Test
    void shouldCalculateConfusionMatrixAndClassificationMetrics() {
        ResearchMetrics result = service.evaluate(
                List.of(true, true, false, false, true),
                List.of(true, false, false, true, true)
        );

        assertEquals(2, result.truePositives());
        assertEquals(1, result.falsePositives());
        assertEquals(1, result.trueNegatives());
        assertEquals(1, result.falseNegatives());
        assertEquals(2.0 / 3.0, result.precision(), 0.000001);
        assertEquals(2.0 / 3.0, result.recall(), 0.000001);
        assertEquals(2.0 / 3.0, result.f1Score(), 0.000001);
        assertEquals(3.0 / 5.0, result.accuracy(), 0.000001);
    }

    @Test
    void shouldReturnZeroForUndefinedPrecisionAndRecall() {
        ResearchMetrics result = service.evaluate(
                List.of(false, false),
                List.of(false, false)
        );

        assertEquals(0.0, result.precision());
        assertEquals(0.0, result.recall());
        assertEquals(0.0, result.f1Score());
        assertEquals(1.0, result.accuracy());
    }

    @Test
    void shouldRejectMismatchedLabels() {
        assertThrows(IllegalArgumentException.class,
                () -> service.evaluate(List.of(true), List.of(true, false)));
    }

    @Test
    void shouldRejectEmptyOrNullLabels() {
        assertThrows(IllegalArgumentException.class,
                () -> service.evaluate(List.of(), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> service.evaluate(Arrays.asList(true, null), List.of(true, false)));
    }

    @Test
    void shouldCompareMultipleStrategiesAgainstSharedGroundTruth() {
        var results = service.compare(
                List.of(true, false, true, false),
                Map.of(
                        "GRAPH_GUIDED", List.of(true, false, false, false),
                        "RULE_BASED", List.of(true, true, true, false)
                )
        );

        assertEquals(List.of("GRAPH_GUIDED", "RULE_BASED"),
                new java.util.ArrayList<>(results.keySet()));
        assertEquals(1.0, results.get("GRAPH_GUIDED").precision());
        assertEquals(0.5, results.get("GRAPH_GUIDED").recall());
        assertEquals(2.0 / 3.0, results.get("RULE_BASED").precision(), 0.000001);
    }

    @Test
    void shouldRejectEmptyStrategyComparisons() {
        assertThrows(IllegalArgumentException.class,
                () -> service.compare(List.of(true), Map.of()));
    }
}
