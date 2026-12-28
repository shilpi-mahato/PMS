
package com.pms.performance_management_system.performance_cycle_management.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.appraisal.service.ReleaseReadiness;
import com.pms.performance_management_system.performance_cycle_management.dto.CycleRequest;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleSchedule;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleStatus;
import com.pms.performance_management_system.performance_cycle_management.entity.PerformanceCycle;
import com.pms.performance_management_system.performance_cycle_management.repository.PerformanceCycleRepository;
import com.pms.performance_management_system.performance_cycle_management.dto.CycleResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PerformanceCycleServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 4, 1);

    @Mock
    private PerformanceCycleRepository cycles;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private AuditLog audit;

    @Mock
    private ReleaseReadiness releaseReadiness;

    private Clock clock;

    private PerformanceCycleService service;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(
                Instant.parse("2027-04-01T00:00:00Z"),
                ZoneId.of("UTC")
        );

        service = new PerformanceCycleService(cycles, releaseReadiness, clock, currentUser, audit);
    }

    @Test
    void createsCycleWithoutL3ScoringConfiguration() {
        CycleRequest request = request(null);

        when(cycles.save(any(PerformanceCycle.class)))
                .thenAnswer(invocation -> {
                    PerformanceCycle saved = invocation.getArgument(0);
                    ReflectionTestUtils.setField(saved, "id", 1L);
                    return saved;
                });

        var response = service.create(request);

        assertThat(response.name()).isEqualTo("Annual Review 2027");
        assertThat(response.status()).isEqualTo(CycleStatus.DRAFT);
        verify(cycles).save(any(PerformanceCycle.class));
    }

    @Test
    void rejectsCycleWithInvalidSchedule() {
        CycleSchedule invalidSchedule = new CycleSchedule(
                TODAY,
                TODAY.plusYears(1),
                TODAY.plusDays(10),
                TODAY.plusDays(5),
                TODAY.plusDays(15),
                TODAY.plusDays(20),
                TODAY.plusDays(25)
        );

        CycleRequest request = new CycleRequest(
                "Annual Review 2027",
                "Annual performance review",
                invalidSchedule,
                null
        );

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Deadlines");

        verify(cycles, never()).save(any(PerformanceCycle.class));
    }

    @Test
    void rejectsOverlappingCycleCreation() {
        CycleRequest request = request(null);

        when(cycles.countOverlapping(
                request.schedule().periodStart(),
                request.schedule().periodEnd(),
                null
        )).thenReturn(1L);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("overlaps");

        verify(cycles, never()).save(any(PerformanceCycle.class));
    }

    @Test
    void updatesDraftCycleSuccessfully() {
        PerformanceCycle cycle = existingDraftCycle(1L);

        CycleRequest request = request(1L);

        when(cycles.findById(1L)).thenReturn(Optional.of(cycle));

        var response = service.update(1L, request);

        assertThat(response.name()).isEqualTo("Annual Review 2027");
        verify(cycles).flush();
    }

    @Test
    void rejectsUpdateWhenVersionIsOutdated() {
        PerformanceCycle cycle = existingDraftCycle(2L);

        CycleRequest request = request(1L);

        when(cycles.findById(1L)).thenReturn(Optional.of(cycle));

        assertThatThrownBy(() -> service.update(1L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("changed by someone else");

        verify(cycles, never()).flush();
    }

    @Test
    void rejectsUpdateWhenCycleIsNotDraft() {
        PerformanceCycle cycle = existingDraftCycle(1L);

        ReflectionTestUtils.setField(
                cycle,
                "status",
                CycleStatus.LAUNCHED
        );

        CycleRequest request = request(1L);

        when(cycles.findById(1L)).thenReturn(Optional.of(cycle));

        assertThatThrownBy(() -> service.update(1L, request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only a draft cycle");

        verify(cycles, never()).flush();
    }

    @Test
    void deletesDraftCycleSuccessfully() {
        PerformanceCycle cycle = existingDraftCycle(1L);

        when(cycles.findById(1L)).thenReturn(Optional.of(cycle));

        service.delete(1L);

        verify(cycles).delete(cycle);
    }

    @Test
    void rejectsDeletionWhenCycleIsNotDraft() {
        PerformanceCycle cycle = existingDraftCycle(1L);

        ReflectionTestUtils.setField(
                cycle,
                "status",
                CycleStatus.LAUNCHED
        );

        when(cycles.findById(1L)).thenReturn(Optional.of(cycle));

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BusinessRuleException.class);

        verify(cycles, never()).delete(any(PerformanceCycle.class));
    }

    @Test
    void throwsNotFoundWhenCycleDoesNotExist() {
        when(cycles.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Cycle not found");
    }

    @Test
    void rejectsNullCycleId() {
        assertThatThrownBy(() -> service.get(null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Cycle ID is required");
    }

    @Test
    void releaseReadinessRequiresValidEvaluationsEvenWhenProgressIsOneHundredPercent() {
        PerformanceCycle incomplete = launchedCycle(1L);
        PerformanceCycle ready = launchedCycle(2L);
        when(cycles.search(anyString(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(incomplete, ready)));
        when(cycles.findProgressCounts(List.of(1L, 2L))).thenReturn(List.of(
                new Object[] {1L, "L3_SUBMITTED", 1L},
                new Object[] {2L, "L3_SUBMITTED", 1L}
        ));
        when(releaseReadiness.incompleteByCycleIds(List.of(1L, 2L))).thenReturn(Map.of(
                1L, List.of(new ReleaseReadiness.IncompleteEmployee(
                        "EMP001", List.of("L3 Review (not submitted)")
                ))
        ));

        var response = service.list("", 0, 20);

        assertThat(response.items()).extracting(CycleResponse::progressPercent).containsExactly(100, 100);
        assertThat(response.items()).extracting(CycleResponse::releaseReady).containsExactly(false, true);
    }

    private PerformanceCycle existingDraftCycle(Long version) {
        PerformanceCycle cycle = new PerformanceCycle(
                "Annual Review 2027",
                "Annual performance review",
                validSchedule()
        );

        ReflectionTestUtils.setField(cycle, "id", 1L);
        ReflectionTestUtils.setField(cycle, "version", version);

        return cycle;
    }

    private PerformanceCycle launchedCycle(long id) {
        PerformanceCycle cycle = existingDraftCycle(1L);
        ReflectionTestUtils.setField(cycle, "id", id);
        ReflectionTestUtils.setField(cycle, "status", CycleStatus.LAUNCHED);
        return cycle;
    }

    private CycleRequest request(Long version) {
        return new CycleRequest(
                "Annual Review 2027",
                "Annual performance review",
                validSchedule(),
                version
        );
    }

    private CycleSchedule validSchedule() {
        return new CycleSchedule(
                TODAY,
                TODAY.plusYears(1),
                TODAY.plusDays(5),
                TODAY.plusDays(10),
                TODAY.plusDays(15),
                TODAY.plusDays(20),
                TODAY.plusDays(25)
        );
    }
}
