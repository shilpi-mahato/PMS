package com.pms.performance_management_system.appraisal.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.appraisal.controller.ReportController;
import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.notification.NotificationService;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ArrayList;
import java.util.stream.IntStream;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;

class AppraisalL3ValidationTest {

    @Test
    void assignedL3ReviewerCanOpenHistoricalReviewRegardlessOfCurrentDesignation() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AppraisalService service = service(db, employeeCycles, currentUser);
        Row employeeCycle = new Row(Map.of(
                "employee_cycle_id", 12L,
                "goal_setting_end", LocalDate.of(2026, 12, 31),
                "l3_reviewer_id", 8L
        ));
        when(employeeCycles.get(12L)).thenReturn(employeeCycle);
        when(employeeCycles.dueDate(eq(employeeCycle), any())).thenReturn(LocalDate.of(2026, 12, 31));
        when(currentUser.employeeId()).thenReturn(8L);
        when(currentUser.isDirector()).thenReturn(false);

        assertThat(service.review(12L, Stage.L3).id()).isEqualTo(12L);
    }

    @Test
    void assignedL1ReviewerCanOpenHistoricalReviewRegardlessOfCurrentDesignation() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AppraisalService service = service(db, employeeCycles, currentUser);
        Row employeeCycle = new Row(Map.of(
                "employee_cycle_id", 12L,
                "goal_setting_end", LocalDate.of(2026, 12, 31),
                "l1_reviewer_id", 8L
        ));
        when(employeeCycles.get(12L)).thenReturn(employeeCycle);
        when(employeeCycles.dueDate(eq(employeeCycle), any())).thenReturn(LocalDate.of(2026, 12, 31));
        when(currentUser.employeeId()).thenReturn(8L);
        when(currentUser.isDirector()).thenReturn(true);

        assertThat(service.review(12L, Stage.L1).id()).isEqualTo(12L);
    }

    @Test
    void pendingL3QueueUsesHistoricalReviewerIdWithoutCurrentDesignationGate() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AppraisalService service = service(db, mock(EmployeeCycles.class), currentUser);
        when(currentUser.employeeId()).thenReturn(8L);
        when(currentUser.isDirector()).thenReturn(false);
        when(db.count(contains("ec.l3_reviewer_id = ?"), any(Object[].class))).thenReturn(0L);
        when(db.list(contains("ec.l3_reviewer_id = ?"), any(Object[].class))).thenReturn(List.of());

        var result = service.pendingReviews("", null, 0, 20);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);

        assertThat(result.total()).isZero();
        verify(db).count(contains("ec.l3_reviewer_id = ?"), args.capture());
        assertThat(args.getValue()).containsSubsequence(8L, 8L, 8L);
    }

    @Test
    void pendingQueueUsesAllCycleReviewerSnapshotsRegardlessOfCurrentDesignation() {
        Db db = mock(Db.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AppraisalService service = service(db, mock(EmployeeCycles.class), currentUser);
        when(currentUser.employeeId()).thenReturn(8L);
        when(currentUser.isDirector()).thenReturn(true);
        when(db.count(contains("COUNT(*)"), any(Object[].class))).thenReturn(0L);
        when(db.list(contains("ec.l3_reviewer_id = ?"), any(Object[].class))).thenReturn(List.of());

        var result = service.pendingReviews("", null, 0, 20);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);

        assertThat(result.total()).isZero();
        verify(db).count(contains("ec.l1_reviewer_id = ?"), args.capture());
        assertThat(args.getValue()).containsSubsequence(8L, 8L, 8L);
    }

    @Test
    void myAppraisalsBuildsItemsFromThePagedRows() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AppraisalService service = service(db, employeeCycles, currentUser);
        LocalDate dueDate = LocalDate.of(2026, 12, 31);

        when(currentUser.employeeId()).thenReturn(7L);
        when(db.count(contains("COUNT(*)"), any(Object[].class))).thenReturn(1L);
        when(db.list(contains("LEFT JOIN evaluation v"), any(Object[].class)))
                .thenReturn(List.of(itemRow("NOT_STARTED", dueDate)));

        var result = service.myAppraisals("", 0, 10);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.items()).containsExactly(new AppraisalService.Item(
                12L, "Midyear", "E001", "Example Employee", "NOT_STARTED", Stage.SELF, dueDate, true
        ));
        verify(db).list(contains("LEFT JOIN evaluation v"), any(Object[].class));
        verifyNoInteractions(employeeCycles);
    }

    @Test
    void pendingReviewsBuildsItemsFromThePagedRows() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AppraisalService service = service(db, employeeCycles, currentUser);
        LocalDate dueDate = LocalDate.of(2026, 12, 20);

        when(currentUser.employeeId()).thenReturn(8L);
        when(db.count(contains("COUNT(*)"), any(Object[].class))).thenReturn(1L);
        when(db.list(contains("LEFT JOIN evaluation v"), any(Object[].class)))
                .thenReturn(List.of(itemRow("L1_SUBMITTED", dueDate)));

        var result = service.pendingReviews("", Stage.L2, 0, 10);

        assertThat(result.items()).containsExactly(new AppraisalService.Item(
                12L, "Midyear", "E001", "Example Employee", "L1_SUBMITTED", Stage.L2, dueDate, false
        ));
        verify(db).list(contains("LEFT JOIN evaluation v"), any(Object[].class));
        verifyNoInteractions(employeeCycles);
    }

    @Test
    void streamsReportScoresInKeysetBatchesAndHonorsTheRowLimit() {
        Db db = mock(Db.class);
        ReportService service = new ReportService(db);
        List<Row> firstBatch = IntStream.rangeClosed(1, 1000)
                .mapToObj(index -> scoreRow("E%04d".formatted(index)))
                .toList();
        List<Row> secondBatch = List.of(scoreRow("E1001"), scoreRow("E1002"));
        doReturn(firstBatch).doReturn(secondBatch)
                .when(db).list(anyString(), any(Object[].class));

        List<ReportService.Score> scores = new ArrayList<>();
        service.streamScores(1L, null, null, "", 1002, scores::add);

        assertThat(scores).hasSize(1002);
        assertThat(scores.get(0).employeeCode()).isEqualTo("E0001");
        assertThat(scores.get(1001).employeeCode()).isEqualTo("E1002");
        verify(db).list(contains("AND e.employee_code > ?"), any(Object[].class));
    }

    @Test
    void exportStreamsAValidWorkbookWithExistingColumns() throws Exception {
        ReportService reports = mock(ReportService.class);
        ReportService.Score score = new ReportService.Score(
                12L, "E001", "Example Employee", "Operations", "Analyst", "RELEASED",
                BigDecimal.valueOf(4), null, null, null, BigDecimal.valueOf(4)
        );
        doAnswer(invocation -> {
            java.util.function.Consumer<ReportService.Score> consumer = invocation.getArgument(5);
            consumer.accept(score);
            return null;
        }).when(reports).streamScores(eq(5L), eq(null), eq(null), eq(""), eq(100_000L), any());

        var response = new ReportController(reports, mock(AppraisalService.class))
                .export(5L, null, null, "");
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        assertThat(response.getHeaders().getFirst("Content-Disposition")).contains("scores.xlsx");
        response.getBody().writeTo(output);

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Code");
            assertThat(sheet.getRow(0).getCell(9).getStringCellValue()).isEqualTo("Final");
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("E001");
            assertThat(sheet.getRow(1).getCell(9).getNumericCellValue()).isEqualTo(4.0);
        }
    }

    @Test
    void createsL3DraftsWithKpiWiseScoringByDefault() {
        Db db = mock(Db.class);
        AppraisalService service = service(db);
        Row employeeCycle = new Row(Map.of(
                "employee_cycle_id", 12L,
                "l3_reviewer_id", 8L
        ));
        Row draft = new Row(Map.of("evaluation_id", 23L));
        when(db.find(contains("FROM evaluation WHERE employee_cycle_id"), eq(12L), eq("L3")))
                .thenReturn(Optional.empty(), Optional.of(draft));

        assertThat(service.findOrCreate(employeeCycle, Stage.L3, 5L)).isSameAs(draft);

        verify(db).update(
                contains("scoring_method, created_by"),
                eq(12L), eq(8L), eq("L3"), eq("KPI_WISE"), eq(5L)
        );
    }

    @Test
    void rejectsFractionalOverallL3ScoresAtSubmission() {
        Db db = mock(Db.class);
        AppraisalService service = service(db);
        Row employeeCycle = new Row(Map.of(
                "employee_cycle_id", 12L,
                "progress_status", "L2_SUBMITTED"
        ));
        Row evaluation = new Row(Map.of(
                "evaluation_id", 23L,
                "status", "DRAFT",
                "scoring_method", "OVERALL",
                "draft_overall_score", new BigDecimal("4.5"),
                "overall_comments", "A sufficiently detailed overall comment"
        ));
        when(db.find(contains("FROM evaluation WHERE employee_cycle_id"), eq(12L), eq("L3")))
                .thenReturn(Optional.of(evaluation));
        when(db.list(contains("SELECT k.category_id"), eq(23L), eq(12L))).thenReturn(List.of());
        when(db.count(contains("COUNT(*)"), eq(23L))).thenReturn(0L);

        assertThatThrownBy(() -> service.submit(employeeCycle, Stage.L3, false, 8L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("whole numbers from 1 to 5");
    }

    @Test
    void nightlyAutoSubmitUsesSavedOverallModeWithoutRequiringAComment() {
        Db db = mock(Db.class);
        AppraisalService service = service(db);
        Row employeeCycle = new Row(Map.of("employee_cycle_id", 12L));
        Row evaluation = new Row(Map.of(
                "evaluation_id", 23L,
                "status", "DRAFT",
                "scoring_method", "OVERALL",
                "draft_overall_score", BigDecimal.valueOf(4)
        ));
        when(db.find(contains("FROM evaluation WHERE employee_cycle_id"), eq(12L), eq("L3")))
                .thenReturn(Optional.of(evaluation));
        when(db.list(contains("SELECT k.category_id"), eq(23L), eq(12L))).thenReturn(List.of());
        when(db.count(contains("FROM evaluation_kpi"), eq(23L))).thenReturn(0L);

        assertThat(service.submit(employeeCycle, Stage.L3, true, null)).isTrue();
    }

    @Test
    void selfReviewStaysLockedThroughGoalSettingEndAndOpensTheFollowingDay() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        LocalDate goalSettingEnd = LocalDate.of(2026, 12, 30);
        Row employeeCycle = new Row(Map.ofEntries(
                Map.entry("employee_cycle_id", 12L),
                Map.entry("employee_id", 7L),
                Map.entry("cycle_name", "Midyear"),
                Map.entry("cycle_status", "LAUNCHED"),
                Map.entry("progress_status", "NOT_STARTED"),
                Map.entry("goal_setting_end", goalSettingEnd),
                Map.entry("self_review_end", LocalDate.of(2027, 1, 5)),
                Map.entry("l1_review_end", LocalDate.of(2027, 1, 10)),
                Map.entry("l2_review_end", LocalDate.of(2027, 1, 15)),
                Map.entry("l3_review_end", LocalDate.of(2027, 1, 20)),
                Map.entry("employee_code", "E001"),
                Map.entry("employee_name", "Example Employee")
        ));
        when(employeeCycles.get(12L)).thenReturn(employeeCycle);
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        when(employeeCycles.dueDate(eq(employeeCycle), any(Stage.class)))
                .thenAnswer(invocation -> {
                    Stage stage = invocation.getArgument(1);
                    return employeeCycle.date(stage.deadlineColumn);
                });
        when(currentUser.employeeId()).thenReturn(7L);
        when(db.find(contains("SELECT due_date_override"), eq(12L), anyString()))
                .thenReturn(Optional.empty());
        when(db.list(contains("FROM employee_cycle_kpi"), eq(12L))).thenReturn(List.of());
        when(db.list(contains("FROM evaluation WHERE employee_cycle_id"), eq(12L))).thenReturn(List.of());

        AppraisalService deadlineDay = new AppraisalService(
                db, employeeCycles, currentUser, mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-30T18:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );
        var stillLocked = deadlineDay.myAppraisal(12L);
        assertThat(stillLocked.goalSettingOpen()).isTrue();
        assertThat(stillLocked.editable()).isFalse();
        assertThatThrownBy(() -> deadlineDay.saveMine(
                12L, new AppraisalService.ReviewRequest(null, null, null, List.of(), null), false
        )).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not yet your turn");

        AppraisalService followingDay = new AppraisalService(
                db, employeeCycles, currentUser, mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-30T19:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );
        var available = followingDay.myAppraisal(12L);
        assertThat(available.goalSettingOpen()).isFalse();
        assertThat(available.editable()).isTrue();
    }

    @Test
    void marksGoalsCompleteForTheActiveEmployeeDuringTheGoalSettingWindow() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        AuditLog audit = mock(AuditLog.class);
        Row employeeCycle = new Row(Map.ofEntries(
                Map.entry("employee_cycle_id", 12L),
                Map.entry("employee_id", 7L),
                Map.entry("employment_status", "ACTIVE"),
                Map.entry("cycle_status", "LAUNCHED"),
                Map.entry("goal_setting_end", LocalDate.of(2026, 12, 30)),
                Map.entry("goal_setting_completed", false)
        ));
        when(employeeCycles.lock(12L)).thenReturn(employeeCycle);
        when(currentUser.employeeId()).thenReturn(7L);
        when(currentUser.userId()).thenReturn(9L);
        AppraisalService service = new AppraisalService(
                db, employeeCycles, currentUser, mock(NotificationService.class), audit,
                Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        service.markGoalsComplete(12L);

        verify(db).update(contains("goal_setting_completed = TRUE"), any(), any(), eq(9L), eq(12L));
        verify(audit).record("EMPLOYEE_CYCLE", 12L, "GOAL_SETTING_COMPLETE", 9L, null);
    }

    @Test
    void rejectsGoalCompletionAfterTheDeadline() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(employeeCycles.lock(12L)).thenReturn(new Row(Map.of(
                "employee_cycle_id", 12L,
                "employee_id", 7L,
                "employment_status", "ACTIVE",
                "cycle_status", "LAUNCHED",
                "goal_setting_end", LocalDate.of(2026, 12, 28),
                "goal_setting_completed", false
        )));
        when(currentUser.employeeId()).thenReturn(7L);
        AppraisalService service = new AppraisalService(
                db, employeeCycles, currentUser, mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        assertThatThrownBy(() -> service.markGoalsComplete(12L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("The goal-setting window is closed");

        verifyNoInteractions(db);
    }

    @Test
    void markingGoalsCompleteAgainIsIdempotent() {
        Db db = mock(Db.class);
        EmployeeCycles employeeCycles = mock(EmployeeCycles.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        when(employeeCycles.lock(12L)).thenReturn(new Row(Map.of(
                "employee_cycle_id", 12L,
                "employee_id", 7L,
                "employment_status", "ACTIVE",
                "cycle_status", "LAUNCHED",
                "goal_setting_end", LocalDate.of(2026, 12, 30),
                "goal_setting_completed", true
        )));
        when(currentUser.employeeId()).thenReturn(7L);
        AppraisalService service = new AppraisalService(
                db, employeeCycles, currentUser, mock(NotificationService.class), mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );

        service.markGoalsComplete(12L);

        verifyNoInteractions(db);
    }

    private static AppraisalService service(Db db) {
        return service(db, mock(EmployeeCycles.class), mock(CurrentUser.class));
    }

    private static AppraisalService service(
            Db db,
            EmployeeCycles employeeCycles,
            CurrentUser currentUser
    ) {
        return new AppraisalService(
                db,
                employeeCycles,
                currentUser,
                mock(NotificationService.class),
                mock(AuditLog.class),
                Clock.fixed(Instant.parse("2026-12-28T12:00:00Z"), ZoneId.of("Asia/Kolkata"))
        );
    }

    private static Row itemRow(String progress, LocalDate dueDate) {
        return new Row(Map.of(
                "employee_cycle_id", 12L,
                "progress_status", progress,
                "cycle_name", "Midyear",
                "employee_code", "E001",
                "employee_name", "Example Employee",
                "goal_setting_end", LocalDate.of(2026, 12, 30),
                "due_date", dueDate
        ));
    }

    private static Row scoreRow(String employeeCode) {
        return new Row(Map.of(
                "employee_cycle_id", 1L,
                "employee_code", employeeCode,
                "name", "Example Employee",
                "department_name", "Operations",
                "designation_name", "Analyst",
                "progress_status", "RELEASED"
        ));
    }
}
