

package com.apisentinel.sentinel.testgeneration;

import com.apisentinel.sentinel.graph.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GraphGuidedTestGeneratorTest {

    private GraphGuidedTestGenerator generator;
    private SecurityGraph graph;

    @BeforeEach
    void setUp() {
        generator = new GraphGuidedTestGenerator();
        graph = new SecurityGraph();

        // Identity nodes
        GraphNode alice = node("alice", NodeType.IDENTITY, "Alice");
        GraphNode bob = node("bob", NodeType.IDENTITY, "Bob");
        GraphNode admin = node("admin", NodeType.IDENTITY, "Admin");

        // Role nodes
        GraphNode customer = node(
                "role-customer", NodeType.ROLE, "CUSTOMER"
        );

        GraphNode administrator = node(
                "role-admin", NodeType.ROLE, "ADMIN"
        );

        // Account resources
        GraphNode account203 = node(
                "account-203", NodeType.RESOURCE, "Alice Account"
        );

        GraphNode account204 = node(
                "account-204", NodeType.RESOURCE, "Bob Account"
        );

        GraphNode paymentResource = node(
                "payment-501", NodeType.RESOURCE, "Payment 501"
        );

        // Account endpoint
        GraphNode accountsEndpoint = node(
                "GET:/api/accounts/{id}",
                NodeType.ENDPOINT,
                "Get account by ID"
        );

        // Payment approval endpoint
        GraphNode approvalEndpoint = node(
                "POST:/api/payments/{id}/approve",
                NodeType.ENDPOINT,
                "Approve payment"
        );

        // Identity-role relationships
        addRelationship(alice, customer, RelationshipType.HAS_ROLE);
        addRelationship(bob, customer, RelationshipType.HAS_ROLE);
        addRelationship(admin, administrator, RelationshipType.HAS_ROLE);

        // Ownership relationships
        addRelationship(alice, account203, RelationshipType.OWNS);
        addRelationship(bob, account204, RelationshipType.OWNS);

        // Account endpoint-resource relationships
        addRelationship(
                accountsEndpoint,
                account203,
                RelationshipType.ACCESSES
        );

        addRelationship(
                accountsEndpoint,
                account204,
                RelationshipType.ACCESSES
        );

        // Approval endpoint requires ADMIN and operates on payment resources.
        addRelationship(
                approvalEndpoint,
                administrator,
                RelationshipType.REQUIRES_ROLE
        );
        addRelationship(
                approvalEndpoint,
                paymentResource,
                RelationshipType.ACCESSES
        );
    }

    @Test
    void shouldGenerateCrossAccountTestsForCustomerIdentities() {

        List<SecurityTestCase> tests = generator.generateTests(graph);

        List<SecurityTestCase> bolaTests = tests.stream()
                .filter(test -> test.testType().equals("BOLA"))
                .toList();

        assertEquals(2, bolaTests.size());

        assertTrue(bolaTests.stream().anyMatch(test ->
                test.identity().equals("alice")
                        && test.endpoint().equals("/api/accounts/204")
                        && test.targetResource().equals("account-204")
        ));

        assertTrue(bolaTests.stream().anyMatch(test ->
                test.identity().equals("bob")
                        && test.endpoint().equals("/api/accounts/203")
                        && test.targetResource().equals("account-203")
        ));
    }

    @Test
    void shouldSupportNamedPathParametersAndKeepEndpointTestIdsUnique() {
        GraphNode alternateEndpoint = node(
                "GET:/api/customer-accounts/{accountId}",
                NodeType.ENDPOINT,
                "Get customer account"
        );

        addRelationship(
                alternateEndpoint,
                node("account-203", NodeType.RESOURCE, "Alice Account"),
                RelationshipType.ACCESSES
        );
        addRelationship(
                alternateEndpoint,
                node("account-204", NodeType.RESOURCE, "Bob Account"),
                RelationshipType.ACCESSES
        );

        List<SecurityTestCase> tests = generator.generateTests(graph);

        List<SecurityTestCase> aliceCrossAccountTests = tests.stream()
                .filter(test -> test.testType().equals("BOLA"))
                .filter(test -> test.identity().equals("alice"))
                .filter(test -> test.targetResource().equals("account-204"))
                .toList();

        assertEquals(2, aliceCrossAccountTests.size());
        assertTrue(aliceCrossAccountTests.stream().anyMatch(test ->
                test.endpoint().equals("/api/customer-accounts/204")
        ));
        assertEquals(
                2,
                aliceCrossAccountTests.stream()
                        .map(SecurityTestCase::testId)
                        .distinct()
                        .count()
        );
    }

    @Test
    void shouldNotGenerateTestsForAdmin() {

        List<SecurityTestCase> tests = generator.generateTests(graph);

        assertFalse(tests.stream()
                .anyMatch(test -> test.identity().equals("admin")));
    }

    @Test
    void shouldNotGenerateTestsForOwnedResources() {

        List<SecurityTestCase> tests = generator.generateTests(graph);

        assertFalse(tests.stream().anyMatch(test ->
                test.testType().equals("BOLA")
                        && test.identity().equals("alice")
                        && test.targetResource().equals("account-203")
        ));

        assertFalse(tests.stream().anyMatch(test ->
                test.testType().equals("BOLA")
                        && test.identity().equals("bob")
                        && test.targetResource().equals("account-204")
        ));
    }

    @Test
    void shouldGenerateGetRequestsWithExpectedStatus404() {

        List<SecurityTestCase> tests = generator.generateTests(graph);

        List<SecurityTestCase> bolaTests = tests.stream()
                .filter(test -> test.testType().equals("BOLA"))
                .toList();

        assertFalse(bolaTests.isEmpty());

        assertTrue(bolaTests.stream().allMatch(test ->
                test.method().equals("GET")
                        && test.expectedStatus() == 404
        ));
    }

    @Test
    void shouldReturnNoTestsWhenGraphIsEmpty() {

        SecurityGraph emptyGraph = new SecurityGraph();

        List<SecurityTestCase> tests =
                generator.generateTests(emptyGraph);

        assertTrue(tests.isEmpty());
    }

    @Test
    void shouldGenerateBflaTestForAliceAgainstAdminEndpoint() {

        List<SecurityTestCase> tests = generator.generateTests(graph);

        assertTrue(tests.stream().anyMatch(test ->
                test.testType().equals("BFLA")
                        && test.identity().equals("alice")
                        && test.method().equals("POST")
                        && test.endpoint().equals(
                                "/api/payments/501/approve"
                        )
                        && test.expectedStatus() == 403
        ));
    }

    @Test
    void shouldGenerateBflaTestForBobAgainstAdminEndpoint() {

        List<SecurityTestCase> tests = generator.generateTests(graph);

        assertTrue(tests.stream().anyMatch(test ->
                test.testType().equals("BFLA")
                        && test.identity().equals("bob")
                        && test.method().equals("POST")
                        && test.endpoint().equals(
                                "/api/payments/501/approve"
                        )
                        && test.expectedStatus() == 403
        ));
    }

    @Test
    void shouldNotGenerateBflaTestForAdmin() {

        List<SecurityTestCase> tests = generator.generateTests(graph);

        assertFalse(tests.stream().anyMatch(test ->
                test.testType().equals("BFLA")
                        && test.identity().equals("admin")
        ));
    }

    @Test
    void shouldGenerateBolaForCustomRoleNamesWithoutCustomerAssumption() {
        SecurityGraph custom = new SecurityGraph();
        GraphNode editorRole = node("role-editor", NodeType.ROLE, "EDITOR");
        GraphNode userA = node("user-a", NodeType.IDENTITY, "User A");
        GraphNode userB = node("user-b", NodeType.IDENTITY, "User B");
        GraphNode docA = node("doc-a", NodeType.RESOURCE, "Document A");
        GraphNode docB = node("doc-b", NodeType.RESOURCE, "Document B");
        GraphNode endpoint = node(
                "GET:/api/documents/{documentId}",
                NodeType.ENDPOINT,
                "Get document"
        );

        custom.addRelationship(userA, editorRole,
                new GraphEdge(RelationshipType.HAS_ROLE, ""));
        custom.addRelationship(userB, editorRole,
                new GraphEdge(RelationshipType.HAS_ROLE, ""));
        custom.addRelationship(userA, docA,
                new GraphEdge(RelationshipType.OWNS, ""));
        custom.addRelationship(userB, docB,
                new GraphEdge(RelationshipType.OWNS, ""));
        custom.addRelationship(endpoint, docA,
                new GraphEdge(RelationshipType.ACCESSES, ""));
        custom.addRelationship(endpoint, docB,
                new GraphEdge(RelationshipType.ACCESSES, ""));

        List<SecurityTestCase> tests = generator.generateTests(custom);

        assertEquals(2, tests.stream()
                .filter(test -> test.testType().equals("BOLA"))
                .count());
        assertTrue(tests.stream().anyMatch(test ->
                test.identity().equals("user-a")
                        && test.targetResource().equals("doc-b")
                        && test.endpoint().equals("/api/documents/b")));
    }

    private GraphNode node(
            String id,
            NodeType type,
            String name) {

        return new GraphNode(id, type, name, "");
    }

    private void addRelationship(
            GraphNode source,
            GraphNode target,
            RelationshipType relationship) {

        graph.addRelationship(
                source,
                target,
                new GraphEdge(relationship, "")
        );
    }
}
