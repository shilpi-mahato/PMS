package com.pms.performance_management_system.common.audit;

import com.pms.performance_management_system.common.Db.Db;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Records who did what and when. Joins the caller's transaction. */
@Component
@RequiredArgsConstructor
public class AuditLog {

    private final Db db;

    public void record(String entity, long entityId, String action, Long userId, String description) {
        String text = description == null || description.length() <= 1000
                ? description : description.substring(0, 1000);
        db.update("""
                INSERT INTO audit_log (entity_type, entity_id, action, performed_by, description)
                VALUES (?, ?, ?, ?, ?)""", entity, entityId, action, userId, text);
    }
}

