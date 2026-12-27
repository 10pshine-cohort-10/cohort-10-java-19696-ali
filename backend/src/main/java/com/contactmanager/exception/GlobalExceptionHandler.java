package com.contactmanager.exception;

import com.contactmanager.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception into the same JSON body ({@link ApiError}) and logs it with SLF4J.
 * Spring MVC's own exceptions (bad JSON, wrong HTTP method, missing parameter, upload too large, ...) are handled
 * by the {@link ResponseEntityExceptionHandler} base class and converted in {@link #handleExceptionInternal}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI(), null);
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiError> handleDuplicate(DuplicateResourceException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI(), null);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> handleBadRequest(BadRequestException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI(), null);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(InvalidCredentialsException ex,
                                                             HttpServletRequest request) {
        return unauthorized(ex.getMessage(), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return unauthorized("Authentication is required to access this resource", request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, "You do not have permission to access this resource",
                request.getRequestURI(), null);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex,
                                                              HttpServletRequest request) {
        Map<String, String> fieldErrors = new TreeMap<>();
        ex.getConstraintViolations().forEach(violation ->
                fieldErrors.merge(violation.getPropertyPath().toString(), violation.getMessage(),
                        (first, second) -> first + "; " + second));
        return build(HttpStatus.BAD_REQUEST, "Validation failed", request.getRequestURI(), fieldErrors);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex,
                                                        HttpServletRequest request) {
        // Log only the exception type: the database message can contain the conflicting (personal) data.
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(),
                ex.getMostSpecificCause().getClass().getSimpleName());
        return build(HttpStatus.CONFLICT, "The request conflicts with existing data", request.getRequestURI(),
                null, false);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred. Please try again later.",
                request.getRequestURI(), null, false);
    }

    /** Bean-validation failures on request bodies: one entry per field, all messages for the field joined. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, List<String>> grouped = new TreeMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> {
            String message = error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage();
            grouped.computeIfAbsent(error.getField(), field -> new ArrayList<>()).add(message);
        });
        Map<String, String> fieldErrors = new TreeMap<>();
        grouped.forEach((field, messages) -> {
            Collections.sort(messages);
            fieldErrors.put(field, String.join("; ", messages));
        });

        String path = pathOf(request);
        log.warn("Validation failed on {}: fields={}", path, fieldErrors.keySet());
        ApiError body = new ApiError(Instant.now(), status.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Validation failed", path, fieldErrors);
        return ResponseEntity.status(status).headers(headers).body(body);
    }

    /** Every other Spring MVC exception (malformed JSON, 404, 405, 415, upload too large, ...). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        String reason = status == null ? "Error" : status.getReasonPhrase();
        String message = reason;
        if (ex instanceof HttpMessageNotReadableException) {
            message = "The request body is missing or malformed";
        } else if (body instanceof ProblemDetail problem && problem.getDetail() != null) {
            message = problem.getDetail();
        } else if (ex instanceof ErrorResponse errorResponse && errorResponse.getBody().getDetail() != null) {
            message = errorResponse.getBody().getDetail();
        }

        String path = pathOf(request);
        if (statusCode.is5xxServerError()) {
            log.error("Request failed: status={} path={} message={}",
                    statusCode.value(), path, sanitize(message), ex);
        } else {
            log.warn("Request failed: status={} path={} message={}",
                    statusCode.value(), path, sanitize(message));
        }
        ApiError apiError = new ApiError(Instant.now(), statusCode.value(), reason, message, path, null);
        return ResponseEntity.status(statusCode).headers(headers).body(apiError);
    }

    /** RFC 9110 requires a challenge on every 401; SecurityErrorHandler sends the same one. */
    private ResponseEntity<ApiError> unauthorized(String message, HttpServletRequest request) {
        ResponseEntity<ApiError> response = build(HttpStatus.UNAUTHORIZED, message, request.getRequestURI(), null);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(response.getBody());
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message, String path,
                                           Map<String, String> fieldErrors) {
        return build(status, message, path, fieldErrors, true);
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message, String path,
                                           Map<String, String> fieldErrors, boolean logWarning) {
        if (logWarning) {
            log.warn("Request failed: status={} path={} message={}", status.value(), path, sanitize(message));
        }
        ApiError body = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message, path,
                fieldErrors);
        return ResponseEntity.status(status).body(body);
    }

    /** Messages may echo user input; strip control characters so nobody can forge log lines. */
    private static String sanitize(String message) {
        return message == null ? null : message.replaceAll("\\p{Cntrl}", "_");
    }

    private static String pathOf(WebRequest request) {
        return request instanceof ServletWebRequest servletRequest
                ? servletRequest.getRequest().getRequestURI()
                : null;
    }
}
