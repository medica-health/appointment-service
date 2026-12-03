package com.cdac.appointment.audit;

import com.cdac.appointment.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Writes audit entries (FR-ADM-3). Runs in its own transaction so an audit failure never fails the
 * business operation; call it after the operation commits.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    public static final String SERVICE = "appointment-service";

    private final AuditEntryRepository entries;

    public AuditService(AuditEntryRepository entries) {
        this.entries = entries;
    }

    /** Record an action by the signed-in user ({@code actor} may be null for system jobs). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(CurrentUser actor, String action, String entityType, Object entityId, Map<String, Object> details) {
        record(actor == null ? null : actor.id(), actor == null ? null : actor.role().name(),
                action, entityType, entityId == null ? null : entityId.toString(), SERVICE, details);
    }

    /** Also used by {@code POST /api/internal/audit} for entries sent by other services. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID actorId, String actorRole, String action, String entityType, String entityId,
                       String sourceService, Map<String, Object> details) {
        try {
            AuditEntry e = new AuditEntry();
            e.setActorId(actorId);
            e.setActorRole(actorRole);
            e.setAction(action);
            e.setEntityType(entityType);
            e.setEntityId(entityId);
            e.setSourceService(sourceService);
            e.setDetails(details);
            entries.save(e);
        } catch (RuntimeException ex) {
            log.error("Audit entry {} {} {} not written: {}", action, entityType, entityId, ex.getMessage());
        }
    }
}
