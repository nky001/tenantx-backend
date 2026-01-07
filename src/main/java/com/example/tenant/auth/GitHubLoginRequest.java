package com.example.tenant.auth;

import java.util.UUID;

public class GitHubLoginRequest {
    private String accessToken;
    private UUID organizationId;

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }
}