package com.foodwise.backend.exception;

import com.foodwise.backend.common.db.PgErrorClassifier;
import com.foodwise.backend.dto.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.databind.exc.InvalidFormatException;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Global exception handler translating application, validation, and database errors.
 * Preserves ApiResponse for /api/auth/** endpoints and uses CoreErrorResponse (v1.3.2 §13.6)
 * for all core module endpoints.
 */
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;
    private final PgErrorClassifier pgErrorClassifier;

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> handleValidationException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        if (isAuthEndpoint(request)) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Validation failed", errors));
        }
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.BAD_REQUEST.value(),
                        CoreErrorCodes.VALIDATION_FAILED,
                        "Validation failed",
                        Map.of("fields", errors)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (ex.getCause() instanceof InvalidFormatException invalidFormat) {
            String fieldPath = invalidFormat.getPath().stream()
                    .map(ref -> ref.getPropertyName() != null ? ref.getPropertyName() : String.valueOf(ref.getIndex()))
                    .collect(Collectors.joining("."));
            if (!fieldPath.isEmpty()) {
                errors.put(fieldPath, "Invalid value");
            }
        }
        if (isAuthEndpoint(request)) {
            if (!errors.isEmpty()) {
                return ResponseEntity
                        .status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponse.error("Validation failed", errors));
            }
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Invalid request body"));
        }
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.BAD_REQUEST.value(),
                        CoreErrorCodes.VALIDATION_FAILED,
                        "Invalid request body",
                        errors.isEmpty() ? null : Map.of("fields", errors)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<CoreErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.BAD_REQUEST.value(),
                        CoreErrorCodes.VALIDATION_FAILED,
                        "Invalid parameter: " + ex.getName()));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<?> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        if (isAuthEndpoint(request)) {
            return ResponseEntity
                    .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .body(ApiResponse.error("Unsupported media type"));
        }
        return ResponseEntity
                .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.UNSUPPORTED_MEDIA_TYPE.value(),
                        CoreErrorCodes.VALIDATION_FAILED,
                        "Unsupported media type"));
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateEmail(DuplicateEmailException ex) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidCredentials(InvalidCredentialsException ex) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(UnauthorizedTenantException.class)
    public ResponseEntity<CoreErrorResponse> handleUnauthorizedTenant(UnauthorizedTenantException ex) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.UNAUTHORIZED.value(),
                        "UNAUTHORIZED",
                        ex.getMessage()));
    }

    @ExceptionHandler(CoreApiException.class)
    public ResponseEntity<CoreErrorResponse> handleCoreApiException(CoreApiException ex) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(ex.getStatus());
        if (CoreErrorCodes.PREDICTION_CONTENTION.equals(ex.getCode())) {
            builder.header(HttpHeaders.RETRY_AFTER, "2");
        }
        return builder.body(CoreErrorResponse.of(
                clock.instant(),
                ex.getStatus().value(),
                ex.getCode(),
                ex.getMessage(),
                ex.getDetails()));
    }

    @ExceptionHandler({CannotAcquireLockException.class, PessimisticLockingFailureException.class})
    public ResponseEntity<CoreErrorResponse> handleLockFailure(Exception ex) {
        pgErrorClassifier.extractPgError(ex).ifPresent(info ->
                log.warn("Database lock contention: sqlState={}, constraint={}", info.sqlState(), info.constraintName()));
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .header(HttpHeaders.RETRY_AFTER, "2")
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.CONFLICT.value(),
                        CoreErrorCodes.PREDICTION_CONTENTION,
                        "Resource is currently busy; please retry."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<?> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        if (isAuthEndpoint(request)) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("Email is already registered"));
        }

        var pgInfoOpt = pgErrorClassifier.extractPgError(ex);
        if (pgInfoOpt.isPresent()) {
            var info = pgInfoOpt.get();
            log.warn("Database integrity violation: sqlState={}, constraint={}", info.sqlState(), info.constraintName());

            if (pgErrorClassifier.isLockOrSerializationFailure(ex)) {
                return ResponseEntity
                        .status(HttpStatus.CONFLICT)
                        .header(HttpHeaders.RETRY_AFTER, "2")
                        .body(CoreErrorResponse.of(
                                clock.instant(),
                                HttpStatus.CONFLICT.value(),
                                CoreErrorCodes.PREDICTION_CONTENTION,
                                "Resource is currently busy; please retry."));
            }
            if ("23505".equals(info.sqlState())) {
                if ("uq_predictions_one_latest".equals(info.constraintName())
                        || "uq_predictions_event_version".equals(info.constraintName())) {
                    return ResponseEntity
                            .status(HttpStatus.CONFLICT)
                            .body(CoreErrorResponse.of(
                                    clock.instant(),
                                    HttpStatus.CONFLICT.value(),
                                    CoreErrorCodes.PREDICTION_WRITE_CONFLICT,
                                    "Concurrent prediction write detected; please read the latest prediction."));
                }
                return ResponseEntity
                        .status(HttpStatus.CONFLICT)
                        .body(CoreErrorResponse.of(
                                clock.instant(),
                                HttpStatus.CONFLICT.value(),
                                CoreErrorCodes.DUPLICATE_RESOURCE,
                                "A conflicting resource already exists."));
            }
            if ("23514".equals(info.sqlState()) && "trg_events_lineage_lock".equals(info.constraintName())) {
                return ResponseEntity
                        .status(HttpStatus.CONFLICT)
                        .body(CoreErrorResponse.of(
                                clock.instant(),
                                HttpStatus.CONFLICT.value(),
                                CoreErrorCodes.LINEAGE_LOCKED,
                                "Feedback lineage is locked for this event."));
            }
            if ("23503".equals(info.sqlState()) && "fk_ed_dish_org_unit".equals(info.constraintName())) {
                return ResponseEntity
                        .status(HttpStatus.CONFLICT)
                        .body(CoreErrorResponse.of(
                                clock.instant(),
                                HttpStatus.CONFLICT.value(),
                                CoreErrorCodes.DEFAULT_UNIT_LOCKED,
                                "Dish unit cannot be modified while referenced by an event."));
            }
        } else {
            log.error("Unclassified DataIntegrityViolationException", ex);
        }

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.INTERNAL_SERVER_ERROR.value(),
                        CoreErrorCodes.INTERNAL_ERROR,
                        "An unexpected data integrity error occurred."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> handleUnexpectedException(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error occurred", ex);
        if (isAuthEndpoint(request)) {
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("An unexpected error occurred"));
        }
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(CoreErrorResponse.of(
                        clock.instant(),
                        HttpStatus.INTERNAL_SERVER_ERROR.value(),
                        CoreErrorCodes.INTERNAL_ERROR,
                        "An unexpected error occurred"));
    }

    private boolean isAuthEndpoint(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri != null && uri.startsWith("/api/auth/");
    }
}
