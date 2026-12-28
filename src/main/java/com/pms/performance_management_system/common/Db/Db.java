package com.pms.performance_management_system.common.Db;


import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

/** Thin wrapper over JdbcClient. Values are always bound as parameters, never concatenated. */
@Component
@RequiredArgsConstructor
public class Db {

    private final JdbcClient jdbc;

    public List<Row> list(String sql, Object... args) {
        return jdbc.sql(sql).params(args).query().listOfRows().stream().map(Row::new).toList();
    }

    public Optional<Row> find(String sql, Object... args) {
        return list(sql, args).stream().findFirst();
    }

    public long count(String sql, Object... args) {
        return list(sql, args).get(0).num("n");
    }

    public int update(String sql, Object... args) {
        return jdbc.sql(sql).params(args).update();
    }

    /** Runs an insert and returns the generated primary key. */
    public long insert(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.sql(sql).params(args).update(keys);
        return keys.getKey().longValue();
    }
}
