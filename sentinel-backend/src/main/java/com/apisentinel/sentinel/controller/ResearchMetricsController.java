package com.apisentinel.sentinel.controller;

import com.apisentinel.sentinel.research.ResearchMetrics;
import com.apisentinel.sentinel.research.ResearchMetricsRequest;
import com.apisentinel.sentinel.research.ResearchComparisonRequest;
import java.util.Map;
import com.apisentinel.sentinel.research.ResearchMetricsService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/research")
public class ResearchMetricsController {

    private final ResearchMetricsService metricsService;

    public ResearchMetricsController(ResearchMetricsService metricsService) {
        this.metricsService = metricsService;
    }

    /**
     * Evaluates a completed labelled experiment. This endpoint does not
     * manufacture ground truth; labels must come from a manually reviewed
     * benchmark or another documented oracle.
     */
    @PostMapping("/metrics")
    public ResearchMetrics evaluate(@RequestBody ResearchMetricsRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Research metrics request is required");
        }
        return metricsService.evaluate(request.groundTruth(), request.predictions());
    }

    /** Compare completed strategies against one aligned ground-truth set. */
    @PostMapping("/metrics/compare")
    public Map<String, ResearchMetrics> compare(
            @RequestBody ResearchComparisonRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Research comparison request is required");
        }
        return metricsService.compare(
                request.groundTruth(), request.predictionsByStrategy());
    }
}
