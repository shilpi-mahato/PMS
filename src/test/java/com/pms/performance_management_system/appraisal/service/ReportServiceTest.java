package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportServiceTest {

    @Test
    void shouldMapScoreRowsAndApplyPaginationArguments() {
        Db db = mock(Db.class);
        Row row = new Row(Map.ofEntries(
                Map.entry("employee_cycle_id", 17L),
                Map.entry("employee_code", "E017"),
                Map.entry("name", "Taylor Employee"),
                Map.entry("department_name", "Operations"),
                Map.entry("designation_name", "Analyst"),
                Map.entry("progress_status", "L3_SUBMITTED"),
                Map.entry("self_score", new BigDecimal("3.00")),
                Map.entry("l1_score", new BigDecimal("4.00")),
                Map.entry("l2_score", new BigDecimal("4.00")),
                Map.entry("l3_score", new BigDecimal("5.00")),
                Map.entry("final_rating", new BigDecimal("5.00"))
        ));
        when(db.list(contains("GROUP BY"), any(Object[].class))).thenReturn(List.of(row));
        ReportService service = new ReportService(db);

        var result = service.scores(5L, 2L, 3L, " Taylor ", 20, 40);

        assertThat(result).containsExactly(new ReportService.Score(
                17L, "E017", "Taylor Employee", "Operations", "Analyst", "L3_SUBMITTED",
                new BigDecimal("3.00"), new BigDecimal("4.00"), new BigDecimal("4.00"),
                new BigDecimal("5.00"), new BigDecimal("5.00")
        ));
    }

    @Test
    void shouldReturnAllRatingBucketsAndRoundFinalScoresForDistribution() {
        Db db = mock(Db.class);
        when(db.list(contains("SELECT ec.final_rating"), any(Object[].class))).thenReturn(List.of(
                new Row(Map.of("final_rating", new BigDecimal("3.49"))),
                new Row(Map.of("final_rating", new BigDecimal("3.50"))),
                new Row(Map.of("final_rating", new BigDecimal("5.00")))
        ));
        ReportService service = new ReportService(db);

        assertThat(service.distribution(5L, null, null, null))
                .containsEntry(1, 0L)
                .containsEntry(2, 0L)
                .containsEntry(3, 1L)
                .containsEntry(4, 1L)
                .containsEntry(5, 1L);
    }

    @Test
    void shouldStreamScoreRowsInEmployeeCodeOrder() {
        Db db = mock(Db.class);
        Row row = new Row(Map.of(
                "employee_cycle_id", 1L,
                "employee_code", "E001",
                "name", "A Employee",
                "department_name", "Operations",
                "designation_name", "Analyst",
                "progress_status", "RELEASED"
        ));
        when(db.list(contains("ORDER BY e.employee_code LIMIT ?"), any(Object[].class)))
                .thenReturn(List.of(row));
        ReportService service = new ReportService(db);
        List<ReportService.Score> received = new ArrayList<>();

        service.streamScores(5L, null, null, "", 100, received::add);

        assertThat(received).hasSize(1);
        assertThat(received.get(0).employeeCode()).isEqualTo("E001");
        assertThat(received.get(0).finalRating()).isNull();
    }

    @Test
    void shouldCountMatchingEmployees() {
        Db db = mock(Db.class);
        when(db.count(contains("COUNT(*) AS n"), any(Object[].class))).thenReturn(2L);

        assertThat(new ReportService(db).scoreCount(5L, 2L, null, "E"))
                .isEqualTo(2L);
    }
}
