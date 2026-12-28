package com.pms.performance_management_system.common.exception_handling;

public class ResourceNotFoundException extends CodedException {

    public ResourceNotFoundException(String message) {
        super(null, message);
    }

    public ResourceNotFoundException(String code, String message) {
        super(code, message);
    }
}