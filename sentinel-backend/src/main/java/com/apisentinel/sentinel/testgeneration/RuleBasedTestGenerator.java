package com.apisentinel.sentinel.testgeneration;

import com.apisentinel.sentinel.dto.EndpointSummary;
import com.apisentinel.sentinel.dto.SecurityGraphDefinition;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Direct pairwise baseline: enumerates identity/resource/endpoint and
 * identity/role/endpoint combinations from the supplied model without graph
 * traversal. It is a generation baseline, not a vulnerability oracle.
 */
@Service
public class RuleBasedTestGenerator {

    public List<SecurityTestCase> generate(SecurityGraphDefinition model) {
        if (model == null) throw new IllegalArgumentException("Security model is required");
        List<SecurityTestCase> tests = new ArrayList<>();
        List<SecurityGraphDefinition.Identity> identities = safe(model.identities());
        List<SecurityGraphDefinition.Resource> resources = safe(model.resources());
        List<EndpointSummary> endpoints = safe(model.endpoints());

        for (var identity : identities) {
            if (identity == null) continue;
            Set<String> owned = safe(model.ownerships()).stream()
                    .filter(edge -> edge != null && identity.id().equals(edge.identityId()))
                    .map(SecurityGraphDefinition.Ownership::resourceId)
                    .collect(Collectors.toSet());
            if (owned.isEmpty()) continue;

            for (var resource : resources) {
                if (resource == null || owned.contains(resource.id())) continue;
                String owner = safe(model.ownerships()).stream()
                        .filter(edge -> edge != null && resource.id().equals(edge.resourceId()))
                        .map(SecurityGraphDefinition.Ownership::identityId)
                        .findFirst().orElse(null);
                if (owner == null || owner.equals(identity.id())) continue;

                for (var endpoint : endpoints) {
                    if (endpoint == null || !Set.of("GET", "PUT", "PATCH", "DELETE")
                            .contains(endpoint.method().toUpperCase(Locale.ROOT))) continue;
                    String endpointId = endpoint.method().toUpperCase(Locale.ROOT) + ":" + endpoint.path();
                    boolean accesses = safe(model.endpointAccesses()).stream()
                            .anyMatch(edge -> edge != null
                                    && endpointId.equals(edge.endpointId())
                                    && resource.id().equals(edge.resourceId()));
                    if (!accesses) continue;
                    String path = substituteSingleParameter(endpoint.path(), resource.id());
                    if (path == null) continue;
                    String key = endpointId.replaceAll("[^A-Za-z0-9]+", "-");
                    tests.add(new SecurityTestCase(
                            "BOLA-" + identity.id() + "-" + resource.id() + "-" + key,
                            "BOLA", identity.id(), endpoint.method().toUpperCase(Locale.ROOT),
                            path, resource.id(),
                            identity.name() + " attempts to access a resource owned by " + owner,
                            "GET".equalsIgnoreCase(endpoint.method()) ? 404 : 403,
                            "PUT".equalsIgnoreCase(endpoint.method()) || "PATCH".equalsIgnoreCase(endpoint.method())
                                    ? "{}" : null,
                            null, null));
                }
            }
        }

        Map<String, String> roleNames = safe(model.roles()).stream()
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toMap(
                        SecurityGraphDefinition.Role::id,
                        SecurityGraphDefinition.Role::name,
                        (first, duplicate) -> first));
        for (var endpoint : endpoints) {
            if (endpoint == null) continue;
            String endpointId = endpoint.method().toUpperCase(Locale.ROOT) + ":" + endpoint.path();
            List<String> required = safe(model.endpointRoleRequirements()).stream()
                    .filter(edge -> edge != null && endpointId.equals(edge.endpointId()))
                    .map(edge -> roleNames.get(edge.roleId()))
                    .filter(java.util.Objects::nonNull)
                    .toList();
            if (required.isEmpty()) continue;

            String path = endpoint.path();
            List<SecurityGraphDefinition.Resource> accessed = safe(model.endpointAccesses()).stream()
                    .filter(edge -> edge != null && endpointId.equals(edge.endpointId()))
                    .map(edge -> resources.stream().filter(r -> r != null && r.id().equals(edge.resourceId()))
                            .findFirst().orElse(null))
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
            boolean hasParameter = path.matches(".*\\{[^/{}]+\\}.*");
            if (hasParameter && accessed.isEmpty()) continue;
            List<SecurityGraphDefinition.Resource> targets = hasParameter
                    ? accessed : java.util.Collections.singletonList(null);

            for (var identity : identities) {
                if (identity == null) continue;
                Set<String> assignedRoles = safe(model.identityRoles()).stream()
                        .filter(edge -> edge != null && identity.id().equals(edge.identityId()))
                        .map(edge -> roleNames.get(edge.roleId()))
                        .filter(java.util.Objects::nonNull)
                        .collect(Collectors.toSet());
                if (required.stream().anyMatch(assignedRoles::contains)) continue;

                for (var target : targets) {
                    String executablePath = target == null ? path : substituteSingleParameter(path, target.id());
                    if (executablePath == null) continue;
                    String suffix = target == null ? "" : "-" + target.id();
                    tests.add(new SecurityTestCase(
                            "BFLA-" + identity.id() + "-"
                                    + endpointId.replace(":", "-").replace("/", "-")
                                    + suffix.replaceAll("[^A-Za-z0-9-]", "-"),
                            "BFLA", identity.id(), endpoint.method(), executablePath,
                            target == null ? "authorization-policy" : target.id(),
                            identity.name() + " attempts to access an endpoint requiring "
                                    + String.join(", ", required),
                            403));
                }
            }
        }
        return tests;
    }

    private String substituteSingleParameter(String path, String resourceId) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\{[^/{}]+\\}").matcher(path);
        if (!matcher.find()) return null;
        String parameter = matcher.group();
        if (matcher.find()) return null;
        int separator = resourceId.indexOf('-');
        String value = separator >= 0 && separator < resourceId.length() - 1
                ? resourceId.substring(separator + 1) : resourceId;
        return path.replace(parameter, value);
    }

    private <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }
}
