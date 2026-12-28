package com.pms.performance_management_system.common.audit;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditHistoryService {

    private static final String FROM = """
            FROM audit_log a
            LEFT JOIN app_user u ON u.user_id = a.performed_by
            """;

    private final JdbcClient jdbc;

    @Transactional(readOnly = true)
    public PageResponse<AuditEntry> list(
            String query,
            String entityType,
            String action,
            LocalDate from,
            LocalDate to,
            int page,
            int size
    ) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("The start date must not be after the end date.");
        }

        String search = query == null ? "" : query.trim();
        if (search.length() > 100) {
            throw new BusinessRuleException("Search text must be 100 characters or fewer.");
        }

        List<Object> parameters = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (!search.isEmpty()) {
            where.append("""
                     AND (LOWER(a.entity_type) LIKE ? OR LOWER(a.action) LIKE ?
                          OR LOWER(COALESCE(u.username, 'SYSTEM_JOB')) LIKE ?
                          OR LOWER(COALESCE(a.description, '')) LIKE ?)
                    """);
            String term = "%" + search.toLowerCase(java.util.Locale.ROOT) + "%";
            parameters.add(term);
            parameters.add(term);
            parameters.add(term);
            parameters.add(term);
        }
        if (entityType != null && !entityType.isBlank()) {
            where.append(" AND a.entity_type = ?");
            parameters.add(entityType.trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (action != null && !action.isBlank()) {
            where.append(" AND a.action = ?");
            parameters.add(action.trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (from != null) {
            where.append(" AND a.performed_at >= ?");
            parameters.add(Timestamp.valueOf(from.atStartOfDay()));
        }
        if (to != null) {
            where.append(" AND a.performed_at < ?");
            parameters.add(Timestamp.valueOf(to.plusDays(1).atStartOfDay()));
        }

        Pageable pageable = Paging.of(page, size, Sort.by(Sort.Direction.DESC, "performedAt"));
        String filter = FROM + where;
        long total = jdbc.sql("SELECT COUNT(*) " + filter)
                .params(parameters.toArray())
                .query(Long.class)
                .single();

        List<Object> pageParameters = new ArrayList<>(parameters);
        pageParameters.add(pageable.getPageSize());
        pageParameters.add(pageable.getOffset());
        List<AuditEntry> entries = jdbc.sql("""
                        SELECT a.audit_log_id, a.entity_type, a.entity_id, a.action,
                               COALESCE(u.username, 'SYSTEM_JOB') AS actor,
                               a.performed_at, a.description
                        """ + filter + """
                         ORDER BY a.performed_at DESC, a.audit_log_id DESC
                         LIMIT ? OFFSET ?
                        """)
                .params(pageParameters.toArray())
                .query((rs, row) -> new AuditEntry(
                        rs.getLong("audit_log_id"),
                        rs.getString("entity_type"),
                        rs.getLong("entity_id"),
                        rs.getString("action"),
                        rs.getString("actor"),
                        rs.getTimestamp("performed_at").toLocalDateTime(),
                        rs.getString("description")
                ))
                .list();

        return new PageResponse<>(entries, pageable.getPageNumber(), pageable.getPageSize(), total);
    }
}
