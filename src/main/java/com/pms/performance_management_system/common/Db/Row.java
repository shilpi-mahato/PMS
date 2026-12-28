package com.pms.performance_management_system.common.Db;


import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/** Typed access to one result row. */
public record Row(Map<String, Object> values) {

    public Long id(String column) {
        Object v = values.get(column);
        return v == null ? null : ((Number) v).longValue();
    }

    public long num(String column) {
        Long v = id(column);
        return v == null ? 0 : v;
    }

    public String str(String column) {
        Object v = values.get(column);
        return v == null ? null : v.toString();
    }

    public BigDecimal dec(String column) {
        Object v = values.get(column);
        return v == null ? null : new BigDecimal(v.toString());
    }

    public LocalDate date(String column) {
        Object v = values.get(column);
        if (v == null) {
            return null;
        }
        return v instanceof Date d ? d.toLocalDate() : (LocalDate) v;
    }

    public LocalDateTime dateTime(String column) {
        Object v = values.get(column);
        if (v == null) {
            return null;
        }
        if (v instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (v instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        throw new IllegalArgumentException("Unsupported date-time value for column " + column);
    }

    public boolean bool(String column) {
        Object v = values.get(column);
        return v instanceof Boolean b ? b : v != null && ((Number) v).intValue() != 0;
    }
}

