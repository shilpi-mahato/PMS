package com.pms.performance_management_system.common.exception_handling;

public class ConflictException extends CodedException {

    public ConflictException(String message) {
        super(null, message);
    }

    public ConflictException(String code, String message) {
        super(code, message);
    }
}