
package com.apisentinel.sentinel.service;

import com.apisentinel.sentinel.dto.EndpointSummary;
import com.apisentinel.sentinel.graph.GraphEdge;
import com.apisentinel.sentinel.graph.GraphNode;
import com.apisentinel.sentinel.graph.NodeType;
import com.apisentinel.sentinel.graph.RelationshipType;
import com.apisentinel.sentinel.graph.SecurityGraph;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

import com.apisentinel.sentinel.dto.SecurityGraphDefinition;

@Service
public class SecurityGraphService {

    public SecurityGraph buildBenchmarkGraph(
            List<EndpointSummary> endpoints) {

        SecurityGraph graph = new SecurityGraph();

        // Identity nodes
        GraphNode alice = node(
                "alice", NodeType.IDENTITY, "Alice",
                "Customer benchmark identity"
        );

        GraphNode bob = node(
                "bob", NodeType.IDENTITY, "Bob",
                "Customer benchmark identity"
        );

        GraphNode admin = node(
                "admin", NodeType.IDENTITY, "Admin",
                "Administrator benchmark identity"
        );

        // Role nodes
        GraphNode customerRole = node(
                "role-customer", NodeType.ROLE, "CUSTOMER",
                "Customer role"
        );

        GraphNode adminRole = node(
                "role-admin", NodeType.ROLE, "ADMIN",
                "Administrator role"
        );

        // Resource nodes
        GraphNode aliceAccount = node(
                "account-203", NodeType.RESOURCE, "Account 203",
                "Synthetic account owned by the isolated sentinel_alice identity"
        );

        GraphNode bobAccount = node(
                "account-204", NodeType.RESOURCE, "Account 204",
                "Synthetic account owned by the isolated sentinel_bob identity"
        );

        GraphNode payments = node(
                "payments", NodeType.RESOURCE, "Payments",
                "Payment resources"
        );

        // Payment workflow state nodes
        GraphNode pendingState = node(
                "payment-state-pending",
                NodeType.WORKFLOW_STATE,
                "PENDING",
                "Payment created and awaiting approval or cancellation"
        );

        GraphNode approvedState = node(
                "payment-state-approved",
                NodeType.WORKFLOW_STATE,
                "APPROVED",
                "Payment approved by an administrator"
        );

        GraphNode cancelledState = node(
                "payment-state-cancelled",
                NodeType.WORKFLOW_STATE,
                "CANCELLED",
                "Payment cancelled by its creator"
        );

        // Valid payment workflow transitions
        connect(
                graph,
                pendingState,
                approvedState,
                RelationshipType.TRANSITIONS_TO
        );

        connect(
                graph,
                pendingState,
                cancelledState,
                RelationshipType.TRANSITIONS_TO
        );

        // Identity-role relationships
        connect(graph, alice, customerRole, RelationshipType.HAS_ROLE);
        connect(graph, bob, customerRole, RelationshipType.HAS_ROLE);
        connect(graph, admin, adminRole, RelationshipType.HAS_ROLE);

        // Resource ownership relationships
        connect(graph, alice, aliceAccount, RelationshipType.OWNS);
        connect(graph, bob, bobAccount, RelationshipType.OWNS);

        // Validate endpoint summaries before dereferencing them.
        if (endpoints != null && endpoints.stream().anyMatch(endpoint ->
                endpoint == null || isBlank(endpoint.method()) || isBlank(endpoint.path()))) {
            throw new IllegalArgumentException(
                    "Every benchmark endpoint requires an HTTP method and path");
        }

        // API endpoint nodes and relationships
        if (endpoints != null) {
            Set<String> endpointIds = new HashSet<>();

            for (EndpointSummary endpoint : endpoints) {
                String method = endpoint.method().toUpperCase(Locale.ROOT);
                if (!List.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")
                        .contains(method)) {
                    throw new IllegalArgumentException(
                            "Unsupported benchmark endpoint method: " + method);
                }
                if (!endpoint.path().startsWith("/") || endpoint.path().startsWith("//")
                        || endpoint.path().contains("?") || endpoint.path().contains("#")
                        || endpoint.path().contains("\\")) {
                    throw new IllegalArgumentException(
                            "Benchmark endpoint path must be an absolute API path");
                }
                String path = endpoint.path().toLowerCase(Locale.ROOT);
                String endpointId = method + ":" + endpoint.path();
                if (!endpointIds.add(endpointId)) {
                    throw new IllegalArgumentException("Duplicate benchmark endpoint: " + endpointId);
                }

                GraphNode endpointNode = node(
                        endpointId,
                        NodeType.ENDPOINT,
                        method + " " + endpoint.path(),
                        endpoint.summary()
                );

                graph.addNode(endpointNode);

                // Account endpoint relationships
                if (path.contains("account")) {

                    connect(
                            graph,
                            endpointNode,
                            aliceAccount,
                            RelationshipType.ACCESSES
                    );

                    connect(
                            graph,
                            endpointNode,
                            bobAccount,
                            RelationshipType.ACCESSES
                    );
                }

                // Payment endpoint relationships
                if (path.contains("payment")) {

                    connect(
                            graph,
                            endpointNode,
                            payments,
                            RelationshipType.ACCESSES
                    );

                    // Payment creation modifies payment resources.
                    if (method.equals("POST")
                            && !path.endsWith("/approve")
                            && !path.endsWith("/cancel")) {

                        connect(
                                graph,
                                endpointNode,
                                payments,
                                RelationshipType.CREATES
                        );
                    }

                    // Approval requires the ADMIN role.
                    if (method.equals("POST")
                            && path.endsWith("/approve")) {

                        connect(
                                graph,
                                endpointNode,
                                adminRole,
                                RelationshipType.REQUIRES_ROLE
                        );

                        connect(
                                graph,
                                endpointNode,
                                payments,
                                RelationshipType.APPROVES
                        );
                    }

                    // Cancellation modifies payment resources.
                    if (method.equals("POST")
                            && path.endsWith("/cancel")) {

                        connect(
                                graph,
                                endpointNode,
                                payments,
                                RelationshipType.MODIFIES
                        );
                    }
                }
            }
        }

        return graph;
    }

    /**
     * Builds a graph from an explicit security model. Unlike the benchmark
     * builder, this method does not assume Alice/Bob/Admin or account/payment
     * naming conventions. The caller supplies identities, roles, ownership,
     * endpoint-resource access, and endpoint role requirements.
     */
    public SecurityGraph buildGraph(SecurityGraphDefinition definition) {
        if (definition == null) {
            throw new IllegalArgumentException("Security graph definition is required");
        }

        SecurityGraph graph = new SecurityGraph();
        Map<String, GraphNode> identities = new LinkedHashMap<>();
        Map<String, GraphNode> roles = new LinkedHashMap<>();
        Map<String, GraphNode> resources = new LinkedHashMap<>();
        Map<String, GraphNode> endpointsById = new LinkedHashMap<>();
        Map<String, GraphNode> workflowStates = new LinkedHashMap<>();

        for (var item : safe(definition.identities())) {
            if (item == null) throw new IllegalArgumentException("Identity entries cannot be null");
            addUnique(graph, identities,
                    node(item.id(), NodeType.IDENTITY, item.name(), item.description()), "identity");
        }
        for (var item : safe(definition.roles())) {
            if (item == null) throw new IllegalArgumentException("Role entries cannot be null");
            addUnique(graph, roles,
                    node(item.id(), NodeType.ROLE, item.name(), item.description()), "role");
        }
        for (var item : safe(definition.resources())) {
            if (item == null) throw new IllegalArgumentException("Resource entries cannot be null");
            addUnique(graph, resources,
                    node(item.id(), NodeType.RESOURCE, item.name(), item.description()), "resource");
        }
        for (var endpoint : safe(definition.endpoints())) {
            if (endpoint == null || isBlank(endpoint.path()) || isBlank(endpoint.method())) {
                throw new IllegalArgumentException("Every endpoint requires a path and HTTP method");
            }
            String method = endpoint.method().toUpperCase(Locale.ROOT);
            if (!List.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")
                    .contains(method)) {
                throw new IllegalArgumentException("Unsupported HTTP method: " + method);
            }
            if (!endpoint.path().startsWith("/") || endpoint.path().startsWith("//")
                    || endpoint.path().contains("?") || endpoint.path().contains("#")
                    || endpoint.path().contains("\\")) {
                throw new IllegalArgumentException("Endpoint path must be an absolute API path");
            }
            String id = method + ":" + endpoint.path();
            GraphNode value = node(id, NodeType.ENDPOINT,
                    method + " " + endpoint.path(), endpoint.summary());
            if (endpointsById.putIfAbsent(id, value) != null) {
                throw new IllegalArgumentException("Duplicate endpoint: " + id);
            }
            graph.addNode(value);
        }

        for (var state : safe(definition.workflowStates())) {
            if (state == null) {
                throw new IllegalArgumentException("Workflow state entries cannot be null");
            }
            addUnique(graph, workflowStates,
                    node(state.id(), NodeType.WORKFLOW_STATE, state.name(), state.description()),
                    "workflow state");
        }
        for (var transition : safe(definition.workflowTransitions())) {
            if (transition == null) {
                throw new IllegalArgumentException("Workflow transition entries cannot be null");
            }
            connect(graph,
                    require(workflowStates, transition.fromStateId(), "workflow state"),
                    require(workflowStates, transition.toStateId(), "workflow state"),
                    RelationshipType.TRANSITIONS_TO);
        }
        for (var policy : safe(definition.endpointWorkflowPolicies())) {
            if (policy == null) {
                throw new IllegalArgumentException("Endpoint workflow policy entries cannot be null");
            }
            GraphNode endpoint = require(endpointsById, policy.endpointId(), "endpoint");
            GraphNode requiredState = require(workflowStates, policy.requiredStateId(), "workflow state");
            connect(graph, endpoint, requiredState, RelationshipType.REQUIRES_STATE);
            if (policy.resultingStateId() != null && !policy.resultingStateId().isBlank()) {
                GraphNode resultingState = require(
                        workflowStates, policy.resultingStateId(), "workflow state");
                connect(graph, endpoint, resultingState, RelationshipType.PRODUCES_STATE);
            }
        }

        for (var assignment : safe(definition.identityRoles())) {
            if (assignment == null) throw new IllegalArgumentException("Identity-role entries cannot be null");
            connect(graph, require(identities, assignment.identityId(), "identity"),
                    require(roles, assignment.roleId(), "role"), RelationshipType.HAS_ROLE);
        }
        for (var ownership : safe(definition.ownerships())) {
            if (ownership == null) throw new IllegalArgumentException("Ownership entries cannot be null");
            connect(graph, require(identities, ownership.identityId(), "identity"),
                    require(resources, ownership.resourceId(), "resource"), RelationshipType.OWNS);
        }
        for (var access : safe(definition.endpointAccesses())) {
            if (access == null) throw new IllegalArgumentException("Endpoint-access entries cannot be null");
            connect(graph, require(endpointsById, access.endpointId(), "endpoint"),
                    require(resources, access.resourceId(), "resource"), RelationshipType.ACCESSES);
        }
        for (var requirement : safe(definition.endpointRoleRequirements())) {
            if (requirement == null) throw new IllegalArgumentException("Endpoint-role entries cannot be null");
            connect(graph, require(endpointsById, requirement.endpointId(), "endpoint"),
                    require(roles, requirement.roleId(), "role"), RelationshipType.REQUIRES_ROLE);
        }
        long uniqueNodeIds = graph.getNodes().stream()
                .map(GraphNode::id)
                .distinct()
                .count();
        if (uniqueNodeIds != graph.getNodeCount()) {
            throw new IllegalArgumentException(
                    "Graph node IDs must be globally unique across identities, roles, resources, endpoints, and workflow states");
        }

        return graph;
    }

    private static <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static void addUnique(
            SecurityGraph graph, Map<String, GraphNode> index,
            GraphNode value, String kind) {
        if (isBlank(value.id()) || isBlank(value.name())) {
            throw new IllegalArgumentException("Every " + kind + " requires an ID and name");
        }
        if ("identity".equals(kind)
                && !value.id().matches("[A-Za-z0-9_.-]{1,100}")) {
            throw new IllegalArgumentException(
                    "Identity IDs must contain only letters, digits, underscore, dot, or hyphen (maximum 100 characters)");
        }
        if (index.putIfAbsent(value.id(), value) != null) {
            throw new IllegalArgumentException("Duplicate " + kind + " ID: " + value.id());
        }
        graph.addNode(value);
    }

    private static GraphNode require(
            Map<String, GraphNode> index, String id, String kind) {
        GraphNode value = isBlank(id) ? null : index.get(id);
        if (value == null) {
            throw new IllegalArgumentException("Unknown " + kind + " reference: " + id);
        }
        return value;
    }

    private GraphNode node(
            String id,
            NodeType type,
            String name,
            String description) {

        return new GraphNode(id, type, name, description);
    }

    private void connect(
            SecurityGraph graph,
            GraphNode source,
            GraphNode target,
            RelationshipType relationship) {

        graph.addRelationship(
                source,
                target,
                new GraphEdge(relationship, relationship.name())
        );
    }
}
