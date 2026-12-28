package com.pms.performance_management_system.common.utiity;

import java.util.Locale;
import java.util.UUID;

public final class Codes {
    private Codes() {
    }

    public static String newCode() {
        return UUID.randomUUID().toString().substring(0, 13).toUpperCase(Locale.ROOT);
    }
}
