package com.pms.performance_management_system.common.audit;

import java.time.LocalDateTime;

public record AuditEntry(
        long id,
        String entityType,
        long entityId,
        String action,
        String actor,
        LocalDateTime performedAt,
        String description
) {
}
