package com.pms.performance_management_system.common.exception_handling;

public class BusinessRuleException extends CodedException {

    public BusinessRuleException(String message) {
        super(null, message);
    }

    public BusinessRuleException(String code, String message) {
        super(code, message);
    }
}