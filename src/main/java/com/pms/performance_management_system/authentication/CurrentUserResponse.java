package com.pms.performance_management_system.authentication;

import java.util.List;

public record CurrentUserResponse(
        String username,
        List<String> authorities,
        boolean mustChangePassword,
        boolean director
) {
}
