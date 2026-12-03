package com.cdac.appointment.audit;

import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import com.cdac.appointment.common.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * {@code GET /api/appointments/admin/audit-logs?entityType=&entityId=&actorId=&action=&from=&to=&page=&size=}
 * (FR-ADM-3), ADMIN only: newest first, searchable by entity, actor and action.
 */
@RestController
@RequestMapping("/api/appointments/admin/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    /** TODO: a Specification with one predicate per given filter; order by createdAt desc; actor names via auth-service. */
    @GetMapping
    public ApiResponse<PageResponse<AuditEntryResponse>> search(@RequestParam(required = false) String entityType,
                                                                @RequestParam(required = false) String entityId,
                                                                @RequestParam(required = false) UUID actorId,
                                                                @RequestParam(required = false) String action,
                                                                @RequestParam(required = false) Instant from,
                                                                @RequestParam(required = false) Instant to,
                                                                @PageableDefault(size = 50) Pageable pageable) {
        throw ApiException.notImplemented("FR-ADM-3");
    }

    public record AuditEntryResponse(Long id, UUID actorId, String actorName, String actorRole, String action,
                                     String entityType, String entityId, String sourceService,
                                     Map<String, Object> details, Instant createdAt) {
    }
}
