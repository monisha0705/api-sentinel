package com.apisentinel.sentinel.dto;

import java.util.List;

/**
 * Explicit, project-supplied security model for graph-guided API testing.
 * Credentials are intentionally excluded; this DTO describes authorization
 * and workflow relationships only.
 */
public record SecurityGraphDefinition(
        List<Identity> identities,
        List<Role> roles,
        List<Resource> resources,
        List<IdentityRole> identityRoles,
        List<Ownership> ownerships,
        List<EndpointAccess> endpointAccesses,
        List<EndpointRoleRequirement> endpointRoleRequirements,
        List<EndpointSummary> endpoints,
        List<WorkflowState> workflowStates,
        List<WorkflowTransition> workflowTransitions,
        List<EndpointWorkflowPolicy> endpointWorkflowPolicies
) {
    /** Backward-compatible constructor for graph definitions without workflows. */
    public SecurityGraphDefinition(
            List<Identity> identities,
            List<Role> roles,
            List<Resource> resources,
            List<IdentityRole> identityRoles,
            List<Ownership> ownerships,
            List<EndpointAccess> endpointAccesses,
            List<EndpointRoleRequirement> endpointRoleRequirements,
            List<EndpointSummary> endpoints) {
        this(identities, roles, resources, identityRoles, ownerships,
                endpointAccesses, endpointRoleRequirements, endpoints,
                null, null, null);
    }

    public record Identity(String id, String name, String description) {}
    public record Role(String id, String name, String description) {}
    public record Resource(String id, String name, String description) {}
    public record IdentityRole(String identityId, String roleId) {}
    public record Ownership(String identityId, String resourceId) {}
    public record EndpointAccess(String endpointId, String resourceId) {}
    public record EndpointRoleRequirement(String endpointId, String roleId) {}
    public record WorkflowState(String id, String name, String description) {}
    public record WorkflowTransition(String fromStateId, String toStateId) {}
    public record EndpointWorkflowPolicy(
            String endpointId,
            String requiredStateId,
            String resultingStateId) {}
}
