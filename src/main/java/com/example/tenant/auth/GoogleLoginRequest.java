package com.example.tenant.auth;

import java.util.UUID;

public class GoogleLoginRequest {
    private String idToken;
    private UUID organizationId;

    public String getIdToken() {
        return idToken;
    }

    public void setIdToken(String idToken) {
        this.idToken = idToken;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }
}