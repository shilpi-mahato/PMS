package com.pms.performance_management_system.notification;


import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.security.CurrentUser;
import com.pms.performance_management_system.common.utiity.Paging;
import com.pms.performance_management_system.kpi_management.dto.PageResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** The signed-in user's own inbox. Every query is filtered by the caller's account id. */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    public record Message(long id, String subject, String message, boolean read) {
    }

    private final Db db;
    private final CurrentUser currentUser;

    @GetMapping
    @PreAuthorize("hasAuthority('NOTIFICATIONS:VIEW')")
    public PageResponse<Message> list(@RequestParam(defaultValue = "") String q,
                                      @RequestParam(defaultValue = "false") boolean unreadOnly,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        var paging = Paging.of(page, size, Sort.unsorted());
        String like = "%" + q.strip() + "%";
        String where = """
                FROM notification_log
                WHERE recipient_user_id = ? AND channel = 'IN_APP'
                  AND (subject LIKE ? OR message LIKE ?)
                  AND (? = FALSE OR read_at IS NULL)
                """;
        long total = db.count("SELECT COUNT(*) AS n " + where,
                currentUser.userId(), like, like, unreadOnly);
        List<Message> items = db.list("""
                SELECT notification_log_id, subject, message, read_at
                """ + where + """
                ORDER BY notification_log_id DESC LIMIT ? OFFSET ?""",
                        currentUser.userId(), like, like, unreadOnly,
                        paging.getPageSize(), paging.getOffset())
                .stream()
                .map(r -> new Message(r.num("notification_log_id"), r.str("subject"), r.str("message"),
                        r.values().get("read_at") != null))
                .toList();
        return new PageResponse<>(items, paging.getPageNumber(), paging.getPageSize(), total);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('NOTIFICATIONS:EDIT')")
    public void markRead(@PathVariable long id) {
        db.update("""
                UPDATE notification_log SET read_at = CURRENT_TIMESTAMP(6)
                WHERE notification_log_id = ? AND recipient_user_id = ? AND channel = 'IN_APP'""",
                id, currentUser.userId());
    }
}
