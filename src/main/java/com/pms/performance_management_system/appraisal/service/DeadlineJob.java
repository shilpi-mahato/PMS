package com.pms.performance_management_system.appraisal.service;


import com.pms.performance_management_system.common.audit.SystemAuditorContext;
import java.util.function.LongConsumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs nightly. Each employee has its own transaction so one failure does not stop the rest. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeadlineJob {

    private final DeadlineService deadlines;
    private final SystemAuditorContext systemContext;

    @Scheduled(cron = "${app.jobs.deadline-cron:0 15 0 * * *}", zone = "Asia/Kolkata")
    public void run() {
        log.info("Deadline job starting");
        systemContext.execute(() -> {
            deadlines.housekeeping();
            forEach(deadlines.openEmployeeCycles(), deadlines::processOverdue);
            forEach(deadlines.openEmployeeCycles(), deadlines::remind);
            forEach(deadlines.goalSettingReminderEmployeeCycles(), deadlines::remindGoalSetting);
        });
    }

    private void forEach(java.util.List<Long> ids, LongConsumer action) {
        for (long id : ids) {
            try {
                action.accept(id);
            } catch (RuntimeException ex) {
                log.error("Deadline job failed for employee cycle {}", id, ex);
            }
        }
    }
}
