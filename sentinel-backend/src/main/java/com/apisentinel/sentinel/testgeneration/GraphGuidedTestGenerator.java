
package com.apisentinel.sentinel.testgeneration;

import com.apisentinel.sentinel.graph.GraphNode;
import com.apisentinel.sentinel.graph.NodeType;
import com.apisentinel.sentinel.graph.RelationshipType;
import com.apisentinel.sentinel.graph.SecurityGraph;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class GraphGuidedTestGenerator {

    public List<SecurityTestCase> generateTests(SecurityGraph graph) {

        List<SecurityTestCase> testCases = new ArrayList<>();

        if (graph == null) {
            return testCases;
        }

        Set<GraphNode> nodes = graph.getNodes();

        // Generate Broken Object Level Authorization tests.
        generateBolaTests(graph, nodes, testCases);

        // Generate Broken Function Level Authorization tests.
        generateBflaTests(graph, nodes, testCases);

        return testCases;
    }

    private void generateBolaTests(
            SecurityGraph graph,
            Set<GraphNode> nodes,
            List<SecurityTestCase> testCases) {

        for (GraphNode identity : nodes) {

            if (identity.type() != NodeType.IDENTITY) {
                continue;
            }

            // BOLA is relevant to any identity that owns resources; it must
            // not depend on a benchmark-specific CUSTOMER role name.
            Set<String> ownedResources =
                    graph.getOutgoingRelationships(identity)
                            .stream()
                            .filter(edge ->
                                    edge.relationship() == RelationshipType.OWNS)
                            .map(edge -> graph.getTarget(edge).id())
                            .collect(Collectors.toSet());

            if (ownedResources.isEmpty()) {
                continue;
            }

            for (GraphNode resource : nodes) {

                if (resource.type() != NodeType.RESOURCE
                        || ownedResources.contains(resource.id())) {
                    continue;
                }

                String owner = findOwner(graph, resource);

                if (owner == null || owner.equals(identity.id())) {
                    continue;
                }

                for (GraphNode endpoint : nodes) {

                    if (endpoint.type() != NodeType.ENDPOINT
                            || !isAssociatedWith(graph, endpoint, resource)) {
                        continue;
                    }

                    String endpointMethod = endpoint.id().substring(0, endpoint.id().indexOf(':'));
                    if (!Set.of("GET", "PUT", "PATCH", "DELETE").contains(endpointMethod)) {
                        continue;
                    }

                    String path = extractPath(endpoint);

                    java.util.regex.Matcher parameterMatcher =
                            java.util.regex.Pattern
                                    .compile("\\{[^/{}]+\\}")
                                    .matcher(path);

                    if (!parameterMatcher.find()) {
                        continue;
                    }

                    String pathParameter = parameterMatcher.group();
                    if (parameterMatcher.find()) {
                        // A single resource identifier cannot safely populate
                        // an endpoint containing multiple path parameters.
                        continue;
                    }

                    String endpointPath =
                            path.replace(pathParameter, resourceId(resource));
                    String endpointKey = endpoint.id()
                            .replaceAll("[^A-Za-z0-9]+", "-");

                    testCases.add(new SecurityTestCase(
                            "BOLA-" + identity.id() + "-" + resource.id()
                                    + "-" + endpointKey,
                            "BOLA",
                            identity.id(),
                            endpointMethod,
                            endpointPath,
                            resource.id(),
                            identity.name()
                                    + " attempts to access a resource owned by "
                                    + owner,
                            endpointMethod.equals("GET") ? 404 : 403,
                            endpointMethod.equals("PUT") || endpointMethod.equals("PATCH")
                                    ? "{}" : null,
                            null,
                            null
                    ));
                }
            }
        }
    }

    private void generateBflaTests(
            SecurityGraph graph,
            Set<GraphNode> nodes,
            List<SecurityTestCase> testCases) {

        for (GraphNode endpoint : nodes) {

            if (endpoint.type() != NodeType.ENDPOINT) {
                continue;
            }

            // Find the role required by this endpoint.
            Set<GraphNode> requiredRoles =
                    graph.getOutgoingRelationships(endpoint)
                            .stream()
                            .filter(edge ->
                                    edge.relationship()
                                            == RelationshipType.REQUIRES_ROLE)
                            .map(edge -> graph.getTarget(edge))
                            .collect(Collectors.toSet());

            if (requiredRoles.isEmpty()) {
                continue;
            }

            String endpointId = endpoint.id();
            int separatorIndex = endpointId.indexOf(':');

            if (separatorIndex <= 0) {
                continue;
            }

            String method = endpointId.substring(0, separatorIndex);
            String path = endpointId.substring(separatorIndex + 1);
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("\\{[^/{}]+\\}").matcher(path);
            boolean hasPathParameter = matcher.find();
            String parameter = hasPathParameter ? matcher.group() : null;
            if (hasPathParameter && matcher.find()) {
                // A single resource cannot safely populate multiple path parameters.
                continue;
            }

            List<GraphNode> accessedResources = graph.getOutgoingRelationships(endpoint)
                    .stream()
                    .filter(edge -> edge.relationship() == RelationshipType.ACCESSES)
                    .map(graph::getTarget)
                    .filter(resource -> resource.type() == NodeType.RESOURCE)
                    .toList();
            if (hasPathParameter && accessedResources.isEmpty()) {
                continue;
            }
            List<GraphNode> parameterResources = hasPathParameter
                    ? accessedResources : java.util.Collections.singletonList(null);

            // Identify identities that lack the required role.
            for (GraphNode identity : nodes) {
                if (identity.type() != NodeType.IDENTITY) {
                    continue;
                }

                boolean hasRequiredRole = requiredRoles.stream()
                        .anyMatch(role -> hasRole(graph, identity, role.name()));
                if (hasRequiredRole) {
                    continue;
                }

                for (GraphNode parameterResource : parameterResources) {
                    String executablePath = hasPathParameter
                            ? path.replace(parameter, resourceId(parameterResource))
                            : path;
                    String resourceSuffix = parameterResource == null
                            ? "" : "-" + parameterResource.id();
                    String testId = "BFLA-" + identity.id() + "-"
                            + endpointId.replace(":", "-").replace("/", "-")
                            + resourceSuffix.replaceAll("[^A-Za-z0-9-]", "-");

                    testCases.add(new SecurityTestCase(
                            testId,
                            "BFLA",
                            identity.id(),
                            method,
                            executablePath,
                            parameterResource == null
                                    ? "authorization-policy" : parameterResource.id(),
                            identity.name()
                                    + " attempts to access an endpoint requiring "
                                    + requiredRoles.stream()
                                            .map(GraphNode::name)
                                            .collect(Collectors.joining(", ")),
                            403
                    ));
                }
            }
        }
    }

    private String extractPath(GraphNode endpoint) {

        String endpointId = endpoint.id();

        return endpointId.substring(
                endpointId.indexOf(':') + 1
        );
    }

    private String findOwner(
            SecurityGraph graph,
            GraphNode resource) {

        for (GraphNode node : graph.getNodes()) {

            if (node.type() != NodeType.IDENTITY) {
                continue;
            }

            boolean ownsResource =
                    graph.getOutgoingRelationships(node)
                            .stream()
                            .anyMatch(edge ->
                                    edge.relationship() == RelationshipType.OWNS
                                            && graph.getTarget(edge).equals(resource)
                            );

            if (ownsResource) {
                return node.id();
            }
        }

        return null;
    }

    private boolean isAssociatedWith(
            SecurityGraph graph,
            GraphNode endpoint,
            GraphNode resource) {

        return graph.getOutgoingRelationships(endpoint)
                .stream()
                .anyMatch(edge ->
                        edge.relationship() == RelationshipType.ACCESSES
                                && graph.getTarget(edge).equals(resource)
                );
    }

    private String resourceId(GraphNode resource) {
        String resourceId = resource.id();
        int separator = resourceId.indexOf('-');
        return separator >= 0 && separator < resourceId.length() - 1
                ? resourceId.substring(separator + 1)
                : resourceId;
    }

    private boolean hasRole(
            SecurityGraph graph,
            GraphNode identity,
            String roleName) {

        return graph.getOutgoingRelationships(identity)
                .stream()
                .filter(edge ->
                        edge.relationship() == RelationshipType.HAS_ROLE)
                .map(edge -> graph.getTarget(edge))
                .anyMatch(role -> role.name().equals(roleName));
    }
}

