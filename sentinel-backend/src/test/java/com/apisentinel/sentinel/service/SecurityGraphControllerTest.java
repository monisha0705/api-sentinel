package com.apisentinel.sentinel.service;

import com.apisentinel.sentinel.controller.SecurityGraphController;
import com.apisentinel.sentinel.dto.EndpointSummary;
import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.dto.SecurityGraphResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityGraphControllerTest {

    private final SecurityGraphController controller =
            new SecurityGraphController(new SecurityGraphService());

    @Test
    void configurableGraphEndpointReturnsNodesAndRelationships() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(new SecurityGraphDefinition.Identity("user-1", "User 1", "")),
                List.of(new SecurityGraphDefinition.Role("role-reader", "READER", "")),
                List.of(new SecurityGraphDefinition.Resource("doc-1", "Document 1", "")),
                List.of(new SecurityGraphDefinition.IdentityRole("user-1", "role-reader")),
                List.of(new SecurityGraphDefinition.Ownership("user-1", "doc-1")),
                List.of(new SecurityGraphDefinition.EndpointAccess(
                        "GET:/documents/{id}", "doc-1")),
                List.of(),
                List.of(new EndpointSummary("/documents/{id}", "GET",
                        "getDocument", "Get document", List.of("documents"), 1, false))
        );

        ResponseEntity<SecurityGraphResponse> response =
                controller.buildConfigurableGraph(definition);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().nodeCount() >= 4);
        assertTrue(response.getBody().relationshipCount() >= 3);
        assertTrue(response.getBody().nodes().stream()
                .anyMatch(node -> node.id().equals("GET:/documents/{id}")));
        assertTrue(response.getBody().relationships().stream()
                .anyMatch(edge -> edge.relationship().name().equals("OWNS")));
    }

    @Test
    void configurableGraphEndpointRejectsInvalidReferences() {
        SecurityGraphDefinition definition = new SecurityGraphDefinition(
                List.of(new SecurityGraphDefinition.Identity("user-1", "User 1", "")),
                List.of(), List.of(),
                List.of(new SecurityGraphDefinition.IdentityRole("user-1", "missing")),
                List.of(), List.of(), List.of(), List.of()
        );

        assertThrows(IllegalArgumentException.class,
                () -> controller.buildConfigurableGraph(definition));
    }
}
