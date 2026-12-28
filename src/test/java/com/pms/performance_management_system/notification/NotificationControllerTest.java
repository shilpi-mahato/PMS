package com.pms.performance_management_system.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pms.performance_management_system.common.Db.Db;
import com.pms.performance_management_system.common.Db.Row;
import com.pms.performance_management_system.common.configuration.TestClockConfiguration;
import com.pms.performance_management_system.common.security.CurrentUser;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(NotificationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(TestClockConfiguration.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private Db db;

    @MockitoBean
    private CurrentUser currentUser;

    @Test
    void shouldListOnlyCurrentUsersNotifications() throws Exception {
        when(currentUser.userId()).thenReturn(13L);
        when(db.count(contains("FROM notification_log"), any(Object[].class))).thenReturn(1L);
        when(db.list(contains("SELECT notification_log_id"), any(Object[].class)))
                .thenReturn(List.of(new Row(Map.of(
                        "notification_log_id", 25L,
                        "subject", "Review waiting",
                        "message", "Please complete your review."
                ))));

        mockMvc.perform(get("/api/v1/notifications").param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(25))
                .andExpect(jsonPath("$.items[0].read").value(false));

        verify(currentUser, times(2)).userId();
    }

    @Test
    void shouldMarkOnlyTheCallersNotificationRead() throws Exception {
        when(currentUser.userId()).thenReturn(13L);

        mockMvc.perform(post("/api/v1/notifications/25/read"))
                .andExpect(status().isNoContent());

        verify(db).update(contains("recipient_user_id = ?"), eq(25L), eq(13L));
    }
}
