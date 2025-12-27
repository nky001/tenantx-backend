package com.example.tenant.billing;

import com.example.tenant.audit.AuditService;
import com.example.tenant.security.AuthUser;
import org.springframework.stereotype.Service;

@Service
public class BillingService {

    private final AuditService auditService;

    public BillingService(AuditService auditService) {
        this.auditService = auditService;
    }

    public void subscribe(AuthUser authUser, String plan) {
        auditService.log(authUser.getOrganizationId(), authUser.getUserId(), "SUBSCRIBE", "BILLING", null, null, null, "Subscribed to plan: " + plan);
    }

    public void cancelSubscription(AuthUser authUser) {
        auditService.log(authUser.getOrganizationId(), authUser.getUserId(), "CANCEL_SUBSCRIPTION", "BILLING", null, null, null, "Cancelled subscription");
    }
}