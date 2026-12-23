package com.pms.performance_management_system.common.exception_handling;


public class TooManyAttemptsException extends RuntimeException {
    public TooManyAttemptsException() { super("Too many failed logins. Try again later."); }
}
