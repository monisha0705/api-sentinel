
package com.apisentinel.sentinel.service;

import com.apisentinel.sentinel.dto.EndpointSummary;
import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.graph.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class SecurityGraphServiceTest {

    private final SecurityGraphService service = new SecurityGraphService();

    @Test
    void shouldBuildGraphFromCustomIdentitiesResourcesAndPolicies() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(
                        new SecurityGraphDefinition.Identity("user-a", "User A", "First test identity"),
                        new SecurityGraphDefinition.Identity("user-b", "User B", "Second test identity")
                ),
                List.of(
                        new SecurityGraphDefinition.Role("role-reader", "READER", "Read-only user"),
                        new SecurityGraphDefinition.Role("role-owner", "OWNER", "Resource owner")
                ),
                List.of(
                        new SecurityGraphDefinition.Resource("document-1", "Document 1", "Owned by A"),
                        new SecurityGraphDefinition.Resource("document-2", "Document 2", "Owned by B")
                ),
                List.of(
                        new SecurityGraphDefinition.IdentityRole("user-a", "role-reader"),
                        new SecurityGraphDefinition.IdentityRole("user-b", "role-reader")
                ),
                List.of(
                        new SecurityGraphDefinition.Ownership("user-a", "document-1"),
                        new SecurityGraphDefinition.Ownership("user-b", "document-2")
                ),
                List.of(
                        new SecurityGraphDefinition.EndpointAccess(
                                "GET:/api/documents/{documentId}", "document-1"),
                        new SecurityGraphDefinition.EndpointAccess(
                                "GET:/api/documents/{documentId}", "document-2")
                ),
                List.of(
                        new SecurityGraphDefinition.EndpointRoleRequirement(
                                "DELETE:/api/documents/{documentId}", "role-owner")
                ),
                List.of(
                        new EndpointSummary("/api/documents/{documentId}", "GET",
                                "getDocument", "Get document", List.of("documents"), 1, false),
                        new EndpointSummary("/api/documents/{documentId}", "DELETE",
                                "deleteDocument", "Delete document", List.of("documents"), 1, false)
                )
        );

        SecurityGraph graph = service.buildGraph(definition);

        assertTrue(graph.getNodes().stream().anyMatch(n -> n.id().equals("user-a")));
        assertTrue(graph.getNodes().stream().anyMatch(n -> n.id().equals("document-2")));
        assertTrue(graph.getRelationships().stream().anyMatch(e ->
                e.relationship() == RelationshipType.OWNS
                        && graph.getSource(e).id().equals("user-a")
                        && graph.getTarget(e).id().equals("document-1")));
        assertTrue(graph.getRelationships().stream().anyMatch(e ->
                e.relationship() == RelationshipType.REQUIRES_ROLE
                        && graph.getTarget(e).id().equals("role-owner")));
    }

    @Test
    void shouldRejectUnknownReferencesInCustomGraph() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(new SecurityGraphDefinition.Identity("user-a", "User A", "")),
                List.of(),
                List.of(),
                List.of(new SecurityGraphDefinition.IdentityRole("user-a", "missing-role")),
                List.of(), List.of(), List.of(), List.of()
        );

        assertThrows(IllegalArgumentException.class,
                () -> service.buildGraph(definition));
    }

    @Test
    void shouldRejectNullEntriesInsteadOfThrowingNullPointerException() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                java.util.Arrays.asList(
                        new SecurityGraphDefinition.Identity("user-a", "User A", ""),
                        null),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.buildGraph(definition));
        assertTrue(error.getMessage().contains("Identity entries"));
    }

    @Test
    void shouldRejectDuplicateIdentityIds() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(
                        new SecurityGraphDefinition.Identity("user-a", "User A", ""),
                        new SecurityGraphDefinition.Identity("user-a", "Duplicate", "")),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());

        assertThrows(IllegalArgumentException.class, () -> service.buildGraph(definition));
    }

    @Test
    void shouldRejectBlankReferencesWithUsefulValidationError() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(new SecurityGraphDefinition.Identity("user-a", "User A", "")),
                List.of(), List.of(),
                List.of(new SecurityGraphDefinition.IdentityRole("user-a", " ")),
                List.of(), List.of(), List.of(), List.of());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.buildGraph(definition));
        assertTrue(error.getMessage().contains("Unknown role reference"));
    }

    @Test
    void shouldRejectUnsupportedHttpMethodsInConfigurableEndpoints() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(new EndpointSummary("/documents", "TRACE", "traceDocuments",
                        "Trace documents", List.of("documents"), 1, false)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.buildGraph(definition));
        assertTrue(error.getMessage().contains("Unsupported HTTP method"));
    }

    @Test
    void shouldRejectNonAbsoluteOrQueryBearingEndpointPaths() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(new EndpointSummary("//evil.example/path", "GET", "badPath",
                        "Invalid path", List.of(), 1, false)));

        assertThrows(IllegalArgumentException.class, () -> service.buildGraph(definition));
    }


    @Test
    void shouldRejectBackslashesInConfigurableEndpointPaths() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(new EndpointSummary("/api\\\\..\\\\admin", "GET", "badPath",
                        "Invalid path", List.of(), 0, false)));

        assertThrows(IllegalArgumentException.class, () -> service.buildGraph(definition));
    }

    @Test
    void shouldModelConfigurableWorkflowStatesTransitionsAndEndpointPolicies() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(new SecurityGraphDefinition.Identity("user-a", "User A", "")),
                List.of(new SecurityGraphDefinition.Role("role-approver", "APPROVER", "")),
                List.of(new SecurityGraphDefinition.Resource("invoice-1", "Invoice 1", "")),
                List.of(), List.of(), List.of(), List.of(),
                List.of(new EndpointSummary("/api/invoices/{id}/approve", "POST",
                        "approveInvoice", "Approve invoice", List.of(), 1, false)),
                List.of(
                        new SecurityGraphDefinition.WorkflowState("pending", "PENDING", ""),
                        new SecurityGraphDefinition.WorkflowState("approved", "APPROVED", "")
                ),
                List.of(new SecurityGraphDefinition.WorkflowTransition("pending", "approved")),
                List.of(new SecurityGraphDefinition.EndpointWorkflowPolicy(
                        "POST:/api/invoices/{id}/approve", "pending", "approved"))
        );

        SecurityGraph graph = service.buildGraph(definition);

        assertTrue(graph.getRelationships().stream().anyMatch(edge ->
                edge.relationship() == RelationshipType.TRANSITIONS_TO
                        && graph.getSource(edge).id().equals("pending")
                        && graph.getTarget(edge).id().equals("approved")));
        assertTrue(graph.getRelationships().stream().anyMatch(edge ->
                edge.relationship() == RelationshipType.REQUIRES_STATE
                        && graph.getSource(edge).id().equals("POST:/api/invoices/{id}/approve")
                        && graph.getTarget(edge).id().equals("pending")));
        assertTrue(graph.getRelationships().stream().anyMatch(edge ->
                edge.relationship() == RelationshipType.PRODUCES_STATE
                        && graph.getTarget(edge).id().equals("approved")));
    }

    @Test
    void shouldAddPaymentWorkflowStatesAndTransitions() {
        SecurityGraph graph = service.buildBenchmarkGraph(List.of());

        Set<String> workflowStates = graph.getNodes().stream()
                .filter(node -> node.type() == NodeType.WORKFLOW_STATE)
                .map(GraphNode::name)
                .collect(Collectors.toSet());

        assertEquals(
                Set.of("PENDING", "APPROVED", "CANCELLED"),
                workflowStates
        );

        Set<String> transitions = graph.getRelationships().stream()
                .filter(edge -> edge.relationship() == RelationshipType.TRANSITIONS_TO)
                .map(edge -> {
                    GraphNode source = graph.getSource(edge);
                    GraphNode target = graph.getTarget(edge);
                    return source.name() + "->" + target.name();
                })
                .collect(Collectors.toSet());

        assertEquals(
                Set.of("PENDING->APPROVED", "PENDING->CANCELLED"),
                transitions
        );
    }

    @Test
    void shouldPreserveExistingIdentityAndOwnershipRelationships() {
        SecurityGraph graph = service.buildBenchmarkGraph(List.of());

        assertTrue(graph.getRelationships().stream().anyMatch(edge ->
                edge.relationship() == RelationshipType.HAS_ROLE
        ));

        assertTrue(graph.getRelationships().stream().anyMatch(edge ->
                edge.relationship() == RelationshipType.OWNS
        ));

        assertTrue(graph.getNodes().stream().anyMatch(node ->
                node.id().equals("account-203")
                        && node.description().contains("sentinel_alice")
        ));

        assertTrue(graph.getNodes().stream().anyMatch(node ->
                node.id().equals("account-204")
                        && node.description().contains("sentinel_bob")
        ));
    }
}
