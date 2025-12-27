package com.example.tenant.billing;

import com.example.tenant.security.AuthUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/billing")
public class BillingController {

    private final BillingService billingService;

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @PostMapping("/subscribe")
    public ResponseEntity<String> subscribe(@AuthenticationPrincipal AuthUser authUser, @RequestParam String plan) {
        billingService.subscribe(authUser, plan);
        return ResponseEntity.ok("Subscription successful for plan: " + plan);
    }

    @PostMapping("/cancel")
    public ResponseEntity<String> cancelSubscription(@AuthenticationPrincipal AuthUser authUser) {
        billingService.cancelSubscription(authUser);
        return ResponseEntity.ok("Subscription cancelled");
    }
}