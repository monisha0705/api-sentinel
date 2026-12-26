package com.apisentinel.sentinel.service;

import com.apisentinel.sentinel.graph.GraphEdge;
import com.apisentinel.sentinel.graph.GraphNode;
import com.apisentinel.sentinel.graph.SecurityGraph;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class GraphPathService {
    private static final int MAX_EXPANDED_STATES = 10_000;
    public record PathResult(List<String> nodeIds, List<String> nodeNames,
                             List<String> relationships, int hopCount) {}
    private record State(GraphNode current, List<GraphNode> nodes, List<String> edges) {}

    public List<PathResult> findPaths(SecurityGraph graph, String sourceId, String targetId,
                                      int maxDepth, int maxPaths) {
        if (graph == null || sourceId == null || targetId == null
                || sourceId.isBlank() || targetId.isBlank()) {
            throw new IllegalArgumentException("Graph, source node, and target node are required");
        }
        if (maxDepth < 1 || maxDepth > 8 || maxPaths < 1 || maxPaths > 100) {
            throw new IllegalArgumentException("maxDepth must be 1-8 and maxPaths must be 1-100");
        }
        Map<String, GraphNode> index = new HashMap<>();
        graph.getNodes().forEach(node -> index.put(node.id(), node));
        GraphNode source = index.get(sourceId);
        GraphNode target = index.get(targetId);
        if (source == null || target == null) {
            throw new IllegalArgumentException("Source or target node does not exist in the supplied graph");
        }

        Deque<State> queue = new ArrayDeque<>();
        queue.add(new State(source, List.of(source), List.of()));
        List<PathResult> results = new ArrayList<>();
        int expandedStates = 0;
        while (!queue.isEmpty() && results.size() < maxPaths
                && expandedStates < MAX_EXPANDED_STATES) {
            expandedStates++;
            State state = queue.removeFirst();
            if (state.current().equals(target) && state.nodes().size() > 1) {
                results.add(new PathResult(
                        state.nodes().stream().map(GraphNode::id).toList(),
                        state.nodes().stream().map(GraphNode::name).toList(),
                        state.edges(), state.edges().size()));
                continue;
            }
            if (state.edges().size() >= maxDepth) continue;

            for (GraphEdge edge : graph.getOutgoingRelationships(state.current())) {
                GraphNode next = graph.getTarget(edge);
                if (state.nodes().contains(next)) continue;
                List<GraphNode> nextNodes = new ArrayList<>(state.nodes());
                nextNodes.add(next);
                List<String> nextEdges = new ArrayList<>(state.edges());
                nextEdges.add(edge.relationship().name());
                queue.addLast(new State(next, List.copyOf(nextNodes), List.copyOf(nextEdges)));
            }
        }
        return List.copyOf(results);
    }
}
