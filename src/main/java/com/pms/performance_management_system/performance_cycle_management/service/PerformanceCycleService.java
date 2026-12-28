package com.pms.performance_management_system.performance_cycle_management.service;

import com.pms.performance_management_system.common.exception_handling.BusinessRuleException;
import com.pms.performance_management_system.common.exception_handling.ConflictException;
import com.pms.performance_management_system.common.exception_handling.ResourceNotFoundException;
import com.pms.performance_management_system.common.audit.AuditLog;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.common.utiity.Versions;
import com.pms.performance_management_system.appraisal.domain.Stage;
import com.pms.performance_management_system.appraisal.service.ReleaseReadiness;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import com.pms.performance_management_system.performance_cycle_management.dto.CycleRequest;
import com.pms.performance_management_system.performance_cycle_management.dto.CycleResponse;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleSchedule;
import com.pms.performance_management_system.performance_cycle_management.entity.CycleStatus;
import com.pms.performance_management_system.performance_cycle_management.entity.PerformanceCycle;
import com.pms.performance_management_system.performance_cycle_management.repository.PerformanceCycleRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class PerformanceCycleService {

    private final PerformanceCycleRepository cycles;
    private final ReleaseReadiness releaseReadiness;
    private final Clock clock;
    private final CurrentUser currentUser;
    private final AuditLog audit;

    @Transactional(readOnly = true)
    public PageResponse<CycleResponse> list(String q, int page, int size) {
        return list(q, null, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<CycleResponse> list(String q, CycleStatus status, int page, int size) {

        Pageable pageable = Paging.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "schedule.periodStart")
        );

        String value = q == null ? "" : q.strip().toLowerCase(java.util.Locale.ROOT);
        String query = "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        var cyclesPage = cycles.search(query, status, pageable);
        Map<Long, Map<String, Long>> countsByCycle = new HashMap<>();
        Map<Long, List<ReleaseReadiness.IncompleteEmployee>> incompleteByCycle =
                new HashMap<>();
        List<Long> cycleIds = cyclesPage.getContent().stream()
                .map(PerformanceCycle::getId)
                .toList();
        if (!cycleIds.isEmpty()) {
            incompleteByCycle.putAll(releaseReadiness.incompleteByCycleIds(cycleIds));
            for (Object[] count : cycles.findProgressCounts(cycleIds)) {
                Long cycleId = ((Number) count[0]).longValue();
                String progressStatus = (String) count[1];
                Long statusCount = ((Number) count[2]).longValue();
                countsByCycle.computeIfAbsent(cycleId, ignored -> new HashMap<>())
                        .put(progressStatus, statusCount);
            }
        }

        return PageResponse.of(
                cyclesPage.map(cycle -> CycleResponse.from(
                        cycle,
                        progressPercent(countsByCycle.get(cycle.getId())),
                        cycle.getStatus() == CycleStatus.LAUNCHED
                                && !incompleteByCycle.containsKey(cycle.getId())
                ))
        );
    }

    @Transactional(readOnly = true)
    public CycleResponse get(Long id) {
        var cycle = find(id);
        boolean releaseReady = cycle.getStatus() == CycleStatus.LAUNCHED
                && releaseReadiness.incompleteByCycleIds(List.of(cycle.getId()))
                        .getOrDefault(cycle.getId(), List.of()).isEmpty();
        return CycleResponse.from(cycle, 0, releaseReady);
    }

    public CycleResponse create(CycleRequest request) {
        cycles.findAllForUpdate();

        validate(request.schedule(), null);

        PerformanceCycle cycle = new PerformanceCycle(
                request.name(),
                request.description(),
                request.schedule()
        );

        PerformanceCycle saved = cycles.save(cycle);
        audit.record("CYCLE", saved.getId(), "CREATE", currentUser.userId(), null);
        return CycleResponse.from(saved);
    }

    public CycleResponse update(Long id, CycleRequest request) {
        cycles.findAllForUpdate();

        PerformanceCycle cycle = draft(id);

        Versions.check(cycle.getVersion(), request.version());

        validate(request.schedule(), id);

        cycle.change(
                request.name(),
                request.description(),
                request.schedule()
        );

        cycles.flush();
        audit.record("CYCLE", id, "UPDATE", currentUser.userId(), null);

        return CycleResponse.from(cycle);
    }

    public void delete(Long id) {
        cycles.findAllForUpdate();
        PerformanceCycle cycle = draft(id);
        audit.record("CYCLE", id, "DELETE", currentUser.userId(), null);
        cycles.deleteReviewerOverrides(id);
        cycles.delete(cycle);
    }

    private int progressPercent(Map<String, Long> counts) {
        if (counts == null || counts.isEmpty()) {
            return 0;
        }
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        long completed = counts.entrySet().stream()
                .mapToLong(entry -> Stage.completedStages(entry.getKey()) * entry.getValue())
                .sum();
        return total == 0 ? 0 : (int) (completed * 100 / (total * Stage.values().length));
    }

    private void validate(CycleSchedule schedule, Long ignoreId) {

        String problem = schedule.problem(LocalDate.now(clock));

        if (problem != null) {
            throw new BusinessRuleException(problem);
        }

        if (cycles.countOverlapping(
                schedule.periodStart(),
                schedule.periodEnd(),
                ignoreId
        ) > 0) {
            throw new ConflictException(
                    "The period overlaps another cycle."
            );
        }
    }

    private PerformanceCycle draft(Long id) {

        PerformanceCycle cycle = find(id);

        if (cycle.getStatus() != CycleStatus.DRAFT) {
            throw new BusinessRuleException(
                    "Only a draft cycle can be changed."
            );
        }

        return cycle;
    }

    private PerformanceCycle find(Long id) {

        if (id == null) {
            throw new BusinessRuleException("Cycle ID is required.");
        }

        return cycles.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Cycle not found.")
                );
    }
}