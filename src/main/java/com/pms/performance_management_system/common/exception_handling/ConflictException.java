package com.pms.performance_management_system.common.exception_handling;

public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
