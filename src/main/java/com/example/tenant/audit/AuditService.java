package com.example.tenant.audit;

import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void log(UUID organizationId, UUID actorUserId, String action, String entityType, UUID entityId, String metadata, String traceId, String requestId) {
        AuditLog log = new AuditLog();
        log.setOrganizationId(organizationId);
        log.setActorUserId(actorUserId);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setMetadata(metadata);
        log.setTraceId(traceId);
        log.setRequestId(requestId);
        auditLogRepository.save(log);
    }

    // Convenience methods
    public void logUserAction(UUID organizationId, UUID userId, String action) {
        log(organizationId, userId, action, "USER", userId, null, null, null);
    }

    public void logSystemAction(UUID organizationId, String action) {
        log(organizationId, null, action, null, null, null, null, null);
    }
}