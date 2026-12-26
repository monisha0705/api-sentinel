package com.apisentinel.sentinel.testgeneration;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic heuristic prioritization for generated test cases.
 * Scores are triage hints, not probabilities or empirical vulnerability
 * likelihoods. Original order is preserved for equal scores.
 */
@Service
public class TestCasePrioritizationService {

    public List<PrioritizedTestCase> prioritize(List<SecurityTestCase> testCases) {
        if (testCases == null) {
            throw new IllegalArgumentException("Test cases are required");
        }
        if (testCases.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("Test case entries cannot be null");
        }

        List<ScoredTest> scored = new ArrayList<>();
        for (int index = 0; index < testCases.size(); index++) {
            SecurityTestCase testCase = testCases.get(index);
            Score score = score(testCase);
            scored.add(new ScoredTest(index, testCase, score.value(), score.rationale()));
        }

        scored.sort(Comparator.comparingInt(ScoredTest::score).reversed()
                .thenComparingInt(ScoredTest::originalIndex));

        List<PrioritizedTestCase> ranked = new ArrayList<>();
        for (int index = 0; index < scored.size(); index++) {
            ScoredTest item = scored.get(index);
            ranked.add(new PrioritizedTestCase(
                    index + 1, item.score(), item.rationale(), item.testCase()));
        }
        return List.copyOf(ranked);
    }

    private Score score(SecurityTestCase testCase) {
        String type = testCase.testType() == null
                ? "" : testCase.testType().toUpperCase(Locale.ROOT);
        String method = testCase.method() == null
                ? "" : testCase.method().toUpperCase(Locale.ROOT);

        int score = switch (type) {
            case "BUSINESS_LOGIC" -> 90;
            case "BFLA" -> 80;
            case "BOLA" -> 75;
            case "STATE_VERIFICATION" -> 20;
            default -> 40;
        };
        List<String> reasons = new ArrayList<>();
        reasons.add(switch (type) {
            case "BUSINESS_LOGIC" -> "Business workflow invariant";
            case "BFLA" -> "Restricted function access";
            case "BOLA" -> "Cross-identity resource access";
            case "STATE_VERIFICATION" -> "State-oracle verification";
            default -> "General security test";
        });

        int methodWeight = switch (method) {
            case "DELETE" -> 15;
            case "PUT", "PATCH" -> 12;
            case "POST" -> 10;
            default -> 0;
        };
        if (methodWeight > 0) {
            score += methodWeight;
            reasons.add("state-changing " + method + " operation");
        }
        if (testCase.requestBody() != null && !testCase.requestBody().isBlank()) {
            score += 3;
            reasons.add("request body present");
        }
        if (testCase.precondition() != null && !testCase.precondition().isBlank()) {
            score += 4;
            reasons.add("explicit precondition");
        }
        if (testCase.expectedState() != null && !testCase.expectedState().isBlank()) {
            score += 4;
            reasons.add("expected state assertion");
        }
        if (testCase.targetResource() != null && !testCase.targetResource().isBlank()) {
            score += 2;
            reasons.add("specific target resource");
        }

        return new Score(Math.min(score, 100), String.join("; ", reasons));
    }

    public record PrioritizedTestCase(
            int priorityRank,
            int priorityScore,
            String rationale,
            SecurityTestCase testCase) {}

    private record ScoredTest(
            int originalIndex,
            SecurityTestCase testCase,
            int score,
            String rationale) {}

    private record Score(int value, String rationale) {}
}
