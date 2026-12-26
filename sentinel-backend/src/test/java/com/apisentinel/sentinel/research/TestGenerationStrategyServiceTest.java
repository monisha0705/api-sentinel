package com.apisentinel.sentinel.research;

import com.apisentinel.sentinel.dto.EndpointSummary;
import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import com.apisentinel.sentinel.service.SecurityGraphService;
import com.apisentinel.sentinel.testgeneration.GraphGuidedTestGenerator;
import com.apisentinel.sentinel.testgeneration.RuleBasedTestGenerator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TestGenerationStrategyServiceTest {

    private final TestGenerationStrategyService service =
            new TestGenerationStrategyService(
                    new SecurityGraphService(),
                    new GraphGuidedTestGenerator(),
                    new RuleBasedTestGenerator());

    @Test
    void shouldGenerateComparableRuleGraphAndHybridTestSets() {
        var request = new TestGenerationStrategyRequest(model(),
                List.of("RULE_BASED", "GRAPH_GUIDED", "HYBRID"));

        List<StrategyGenerationResult> results = service.generate(request);

        assertEquals(3, results.size());
        assertEquals("RULE_BASED", results.get(0).strategy());
        assertEquals("GRAPH_GUIDED", results.get(1).strategy());
        assertEquals("HYBRID", results.get(2).strategy());
        assertTrue(results.stream().allMatch(result -> result.generatedTestCount() > 0));
        assertEquals(results.get(0).generatedTestCount(), results.get(1).generatedTestCount());
        assertEquals(results.get(1).generatedTestCount(), results.get(2).generatedTestCount());
        assertTrue(results.stream().allMatch(result -> result.testCases().stream()
                .map(test -> test.testId()).distinct().count() == result.generatedTestCount()));
    }

    @Test
    void shouldRejectUnknownStrategies() {
        assertThrows(IllegalArgumentException.class,
                () -> service.generate(new TestGenerationStrategyRequest(model(), List.of("MAGIC"))));
    }

    private SecurityGraphDefinition model() {
        return new SecurityGraphDefinition(
                List.of(
                        new SecurityGraphDefinition.Identity("user-a", "User A", ""),
                        new SecurityGraphDefinition.Identity("user-b", "User B", ""),
                        new SecurityGraphDefinition.Identity("admin", "Admin", "")),
                List.of(
                        new SecurityGraphDefinition.Role("customer", "CUSTOMER", ""),
                        new SecurityGraphDefinition.Role("admin-role", "ADMIN", "")),
                List.of(
                        new SecurityGraphDefinition.Resource("invoice-101", "Invoice 101", ""),
                        new SecurityGraphDefinition.Resource("invoice-202", "Invoice 202", "")),
                List.of(
                        new SecurityGraphDefinition.IdentityRole("user-a", "customer"),
                        new SecurityGraphDefinition.IdentityRole("user-b", "customer"),
                        new SecurityGraphDefinition.IdentityRole("admin", "admin-role")),
                List.of(
                        new SecurityGraphDefinition.Ownership("user-a", "invoice-101"),
                        new SecurityGraphDefinition.Ownership("user-b", "invoice-202")),
                List.of(
                        new SecurityGraphDefinition.EndpointAccess("GET:/api/invoices/{id}", "invoice-101"),
                        new SecurityGraphDefinition.EndpointAccess("GET:/api/invoices/{id}", "invoice-202"),
                        new SecurityGraphDefinition.EndpointAccess("POST:/api/invoices/{id}/approve", "invoice-101")),
                List.of(new SecurityGraphDefinition.EndpointRoleRequirement(
                        "POST:/api/invoices/{id}/approve", "admin-role")),
                List.of(
                        new EndpointSummary("/api/invoices/{id}", "GET", "getInvoice", "", List.of(), 1, false),
                        new EndpointSummary("/api/invoices/{id}/approve", "POST", "approveInvoice", "", List.of(), 1, false))
        );
    }
}
