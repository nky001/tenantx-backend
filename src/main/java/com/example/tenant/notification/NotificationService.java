package com.example.tenant.notification;

import com.example.tenant.audit.AuditService;
import com.example.tenant.security.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);

    private final AuditService auditService;

    public NotificationService(AuditService auditService) {
        this.auditService = auditService;
    }

    public void sendNotification(AuthUser authUser, String recipientEmail, String message) {
        logger.info("Notification to {}: {}", recipientEmail, message);
        auditService.log(authUser.getOrganizationId(), authUser.getUserId(), "SEND_NOTIFICATION", "NOTIFICATION", null, null, null, "Notified: " + recipientEmail + " - " + message);
    }
}