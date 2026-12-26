package com.apisentinel.sentinel.graph;

public enum RelationshipType {
    HAS_ROLE,
    REQUIRES_ROLE,
    OWNS,
    ACCESSES,
    MODIFIES,
    APPROVES,
    CREATES,
    REQUIRES_STATE,
    PRODUCES_STATE,
    TRANSITIONS_TO
}