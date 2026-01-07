package com.example.tenant.security;

import java.util.UUID;

public class AuthUser {
    private final UUID userId;
    private final UUID organizationId;
    private final String role;

    public AuthUser(UUID userId, UUID organizationId, String role) {
        this.userId = userId;
        this.organizationId = organizationId;
        this.role = role;
    }

    public UUID getUserId() { return userId; }
    public UUID getOrganizationId() { return organizationId; }
    public String getRole() { return role; }
}
