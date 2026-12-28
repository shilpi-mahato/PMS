package com.pms.performance_management_system.common.exception_handling;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String VALIDATION_FAILED = "Validation failed";
    private static final String INTERNAL_ERROR = "An unexpected error occurred";

    private final Clock clock;

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> constraintViolation(
            ConstraintViolationException ex
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        ex.getConstraintViolations().forEach(violation -> {
            String path = violation.getPropertyPath().toString();
            String field = path.substring(path.lastIndexOf('.') + 1);

            fieldErrors.putIfAbsent(field, violation.getMessage());
        });

        return build(
                HttpStatus.BAD_REQUEST,
                VALIDATION_FAILED,
                fieldErrors
        );
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Object> notFound(ResourceNotFoundException ex) {
        return build(
                HttpStatus.NOT_FOUND,
                ex.getCode(),
                ex.getMessage(),
                Map.of()
        );
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<Object> businessRule(BusinessRuleException ex) {
        return build(
                HttpStatus.UNPROCESSABLE_CONTENT,
                ex.getCode(),
                ex.getMessage(),
                Map.of()
        );
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Object> conflict(ConflictException ex) {
        return build(
                HttpStatus.CONFLICT,
                ex.getCode(),
                ex.getMessage(),
                Map.of()
        );
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    public ResponseEntity<Object> tooManyAttempts(
            TooManyAttemptsException ex
    ) {
        return build(
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many failed login attempts. Try again later.",
                Map.of()
        );
    }

    /*
     * Handles invalid username/password exceptions thrown
     * directly by AuthenticationManager during login.
     *
     * Returns a generic message to avoid revealing whether
     * a username exists.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Object> authenticationFailed(
            AuthenticationException ex
    ) {
        log.warn(
                "Authentication failed. Exception type: {}",
                ex.getClass().getSimpleName()
        );

        return build(
                HttpStatus.UNAUTHORIZED,
                "Invalid username or password",
                Map.of()
        );
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<Object> staleData(
            OptimisticLockingFailureException ex
    ) {
        return build(
                HttpStatus.CONFLICT,
                "This record was changed by someone else. Reload and try again.",
                Map.of()
        );
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Object> lockClash(
            PessimisticLockingFailureException ex
    ) {
        log.warn(
                "Database locking conflict. Exception type: {}",
                ex.getClass().getSimpleName()
        );

        return build(
                HttpStatus.CONFLICT,
                "Another change was in progress. Try again.",
                Map.of()
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> integrityViolation(
            DataIntegrityViolationException ex
    ) {
        Throwable cause = ex.getMostSpecificCause();

        log.warn(
                "Database integrity violation. Cause type: {}",
                cause.getClass().getSimpleName()
        );

        return build(
                HttpStatus.CONFLICT,
                "The record conflicts with existing data.",
                Map.of()
        );
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        ex.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.putIfAbsent(
                        error.getField(),
                        error.getDefaultMessage() == null
                                ? "Invalid value"
                                : error.getDefaultMessage()
                )
        );

        return build(
                status,
                VALIDATION_FAILED,
                fieldErrors,
                headers
        );
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex,
            Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request
    ) {
        HttpStatus resolvedStatus = HttpStatus.resolve(statusCode.value());

        String message = resolvedStatus == null
                ? "Request could not be processed."
                : resolvedStatus.getReasonPhrase();

        return build(
                statusCode,
                message,
                Map.of(),
                headers
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Object> accessDenied(AccessDeniedException ex) {
        return build(
                HttpStatus.FORBIDDEN,
                "Access denied",
                Map.of()
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> unexpected(
            Exception ex,
            HttpServletRequest request
    ) {
        log.error(
                "Unhandled request exception. RequestId: {}, Method: {}, Path: {}, ExceptionType: {}",
                request.getRequestId(),
                request.getMethod(),
                request.getRequestURI(),
                ex.getClass().getSimpleName()
        );

        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                INTERNAL_ERROR,
                Map.of()
        );
    }

    private ResponseEntity<Object> build(
            HttpStatusCode status,
            String message,
            Map<String, String> fieldErrors
    ) {
        return build(status, null, message, fieldErrors, new HttpHeaders());
    }

    private ResponseEntity<Object> build(
            HttpStatusCode status,
            String code,
            String message,
            Map<String, String> fieldErrors
    ) {
        return build(status, code, message, fieldErrors, new HttpHeaders());
    }

    private ResponseEntity<Object> build(
            HttpStatusCode status,
            String message,
            Map<String, String> fieldErrors,
            HttpHeaders headers
    ) {
        return build(status, null, message, fieldErrors, headers);
    }

    private ResponseEntity<Object> build(
            HttpStatusCode status,
            String code,
            String message,
            Map<String, String> fieldErrors,
            HttpHeaders headers
    ) {
        HttpStatus resolvedStatus = HttpStatus.resolve(status.value());
        String errorCode = code != null
                ? code
                : resolvedStatus == null ? "HTTP_" + status.value() : resolvedStatus.name();

        ApiError error = new ApiError(clock.instant(), status.value(), errorCode, message, fieldErrors);
        return ResponseEntity.status(status).headers(headers).body(error);
    }
}