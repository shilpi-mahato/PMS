package com.pms.performance_management_system.common.exception_handling;


import lombok.Getter;

@Getter
    public abstract class CodedException extends RuntimeException {

        private final String code;

        protected CodedException(String code, String message) {
            super(message);
            this.code = code;
        }
    }
