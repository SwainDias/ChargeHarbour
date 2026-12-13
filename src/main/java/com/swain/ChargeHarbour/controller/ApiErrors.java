package com.swain.ChargeHarbour.controller;

import java.util.List;
import java.util.Map;

import com.swain.ChargeHarbour.service.ApiException;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiErrors extends ResponseEntityExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiErrors.class);

    @ExceptionHandler(ApiException.class)
    ProblemDetail handleApiException(ApiException error) {
        return problem(error.status(), error.code(), error.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleIntegrityError(DataIntegrityViolationException error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation && violation.getConstraintName() != null) {
                return switch (violation.getConstraintName()) {
                    case "users_email_key" -> conflict("EMAIL_TAKEN", "An account already exists for this email");
                    case "stations_code_key" -> conflict("STATION_CODE_TAKEN", "Station code is already in use");
                    case "chargers_station_id_code_key" ->
                            conflict("CHARGER_CODE_TAKEN", "Charger code is already in use at this station");
                    case "reservations_charger_time_excl" ->
                            conflict("CHARGER_RESERVED", "The charger is reserved during this window");
                    case "charging_sessions_one_active_per_charger_idx" ->
                            conflict("SESSION_ACTIVE", "The charger already has an active session");
                    default -> unexpected(error);
                };
            }
        }
        return unexpected(error);
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> handleLockFailure() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "1")
                .body(problem(HttpStatus.SERVICE_UNAVAILABLE, "LOCK_UNAVAILABLE", "Retry the operation shortly"));
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception error) {
        LOGGER.error("Unhandled request failure", error);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException error,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var body = problem(status, "VALIDATION_FAILED", "One or more request fields are invalid");
        List<Map<String, String>> fields = error.getBindingResult().getFieldErrors().stream()
                .map(field -> Map.of("field", field.getField(), "message", field.getDefaultMessage()))
                .toList();
        body.setProperty("errors", fields);
        return handleExceptionInternal(error, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception error, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        var response = super.handleExceptionInternal(error, body, headers, status, request);
        if (response != null && response.getBody() instanceof ProblemDetail detail
                && (detail.getProperties() == null || !detail.getProperties().containsKey("code"))) {
            detail.setProperty("code", status.value() == 404 ? "NOT_FOUND" : "INVALID_REQUEST");
        }
        return response;
    }

    private static ProblemDetail conflict(String code, String detail) {
        return problem(HttpStatus.CONFLICT, code, detail);
    }

    private static ProblemDetail problem(HttpStatusCode status, String code, String detail) {
        var body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty("code", code);
        return body;
    }
}
