package com.pms.performance_management_system.common.exception_handling;

public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
