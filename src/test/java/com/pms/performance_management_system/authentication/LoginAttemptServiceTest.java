package com.pms.performance_management_system.authentication;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pms.performance_management_system.common.exception_handling.TooManyAttemptsException;
import java.time.Clock;
import org.junit.jupiter.api.Test;

class LoginAttemptServiceTest {

    private final LoginAttemptService service = new LoginAttemptService(Clock.systemUTC());

    @Test
    void locksAfterFiveFailures() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("hr");
        }
        assertThatCode(() -> service.checkAllowed("hr")).doesNotThrowAnyException();

        service.recordFailure("HR");
        assertThatThrownBy(() -> service.checkAllowed("hr"))
                .isInstanceOf(TooManyAttemptsException.class);
    }
}