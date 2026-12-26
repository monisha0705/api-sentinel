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


    public List<GraphPrioritizedTestCase> prioritizeWithGraph(
            List<SecurityTestCase> testCases,
            com.apisentinel.sentinel.graph.SecurityGraph graph) {
        if (graph == null) throw new IllegalArgumentException("Security graph is required");
        List<GraphPrioritizedTestCase> result = new ArrayList<>();
        for (PrioritizedTestCase base : prioritize(testCases)) {
            SecurityTestCase test = base.testCase();
            String evidence = graphEvidence(graph, test);
            int bonus = evidence.isEmpty() ? 0 : 10;
            result.add(new GraphPrioritizedTestCase(base.priorityRank(), base.priorityScore(),
                    Math.min(100, base.priorityScore() + bonus),
                    bonus == 0 ? base.rationale() + "; no matching graph evidence"
                            : base.rationale() + "; graph evidence: " + evidence,
                    test));
        }
        result.sort(Comparator.comparingInt(GraphPrioritizedTestCase::graphPriorityScore).reversed()
                .thenComparingInt(GraphPrioritizedTestCase::originalPriorityRank));
        List<GraphPrioritizedTestCase> ranked = new ArrayList<>();
        for (int i = 0; i < result.size(); i++) {
            GraphPrioritizedTestCase item = result.get(i);
            ranked.add(new GraphPrioritizedTestCase(i + 1, item.originalPriorityRank(),
                    item.graphPriorityScore(), item.rationale(), item.testCase()));
        }
        return List.copyOf(ranked);
    }

    private String graphEvidence(
            com.apisentinel.sentinel.graph.SecurityGraph graph, SecurityTestCase test) {
        if (test.testType() == null || test.identity() == null) return "";
        var identity = graph.getNodes().stream()
                .filter(n -> n.type() == com.apisentinel.sentinel.graph.NodeType.IDENTITY
                        && n.id().equals(test.identity())).findFirst().orElse(null);
        if (identity == null) return "";
        String method = test.method() == null ? "" : test.method().toUpperCase(Locale.ROOT);
        var endpoint = graph.getNodes().stream()
                .filter(n -> n.type() == com.apisentinel.sentinel.graph.NodeType.ENDPOINT)
                .filter(n -> n.id().startsWith(method + ":"))
                .filter(n -> pathMatches(n.id().substring(n.id().indexOf(':') + 1), test.endpoint()))
                .findFirst().orElse(null);
        if (endpoint == null) return "";

        String type = test.testType().toUpperCase(Locale.ROOT);
        if ("BOLA".equals(type) && test.targetResource() != null) {
            var resource = graph.getNodes().stream()
                    .filter(n -> n.type() == com.apisentinel.sentinel.graph.NodeType.RESOURCE
                            && n.id().equals(test.targetResource())).findFirst().orElse(null);
            if (resource == null) return "";
            boolean endpointAccesses = graph.getOutgoingRelationships(endpoint).stream()
                    .anyMatch(e -> e.relationship() == com.apisentinel.sentinel.graph.RelationshipType.ACCESSES
                            && graph.getTarget(e).equals(resource));
            boolean identityOwns = graph.getOutgoingRelationships(identity).stream()
                    .anyMatch(e -> e.relationship() == com.apisentinel.sentinel.graph.RelationshipType.OWNS
                            && graph.getTarget(e).equals(resource));
            boolean otherOwns = graph.getNodes().stream()
                    .filter(n -> n.type() == com.apisentinel.sentinel.graph.NodeType.IDENTITY
                            && !n.equals(identity))
                    .anyMatch(n -> graph.getOutgoingRelationships(n).stream()
                            .anyMatch(e -> e.relationship() == com.apisentinel.sentinel.graph.RelationshipType.OWNS
                                    && graph.getTarget(e).equals(resource)));
            if (endpointAccesses && !identityOwns && otherOwns) {
                return "endpoint accesses a resource owned by a different identity";
            }
        }
        if ("BFLA".equals(type)) {
            var requiredRoles = graph.getOutgoingRelationships(endpoint).stream()
                    .filter(e -> e.relationship() == com.apisentinel.sentinel.graph.RelationshipType.REQUIRES_ROLE)
                    .map(graph::getTarget).toList();
            boolean missingRole = !requiredRoles.isEmpty() && requiredRoles.stream().noneMatch(role ->
                    graph.getOutgoingRelationships(identity).stream()
                            .anyMatch(e -> e.relationship() == com.apisentinel.sentinel.graph.RelationshipType.HAS_ROLE
                                    && graph.getTarget(e).equals(role)));
            if (missingRole) return "identity lacks an endpoint-required role";
        }
        return "";
    }

    private boolean pathMatches(String template, String concrete) {
        if (concrete == null) return false;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\\\{[^/{}]+\\\\}").matcher(template);
        StringBuilder regex = new StringBuilder("^");
        int offset = 0;
        while (matcher.find()) {
            regex.append(java.util.regex.Pattern.quote(template.substring(offset, matcher.start())));
            regex.append("[^/]+");
            offset = matcher.end();
        }
        regex.append(java.util.regex.Pattern.quote(template.substring(offset))).append("$");
        return concrete.matches(regex.toString());
    }

    public record GraphPrioritizedTestCase(
            int graphPriorityRank, int originalPriorityRank, int graphPriorityScore,
            String rationale, SecurityTestCase testCase) {}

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
