package com.example.tenant.organization;

import java.util.UUID;

public class SwitchOrganizationRequest {
    private UUID organizationId;

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }
}
