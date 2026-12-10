package com.hiretrail.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice(basePackages = "com.hiretrail.controller.rest")
public class ApiErrors {
    public record ErrorBody(int status, String message, Map<String, String> fieldErrors) {}

    @ExceptionHandler(Problem.class)
    ResponseEntity<ErrorBody> problem(Problem failure) {
        return response(failure.status, failure.getMessage(), failure.fields);
    }

    @ExceptionHandler(BindException.class)
    ResponseEntity<ErrorBody> validation(BindException failure) {
        Map<String, String> fields = new LinkedHashMap<>();
        failure.getFieldErrors().forEach(e -> fields.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return response(HttpStatus.BAD_REQUEST, "Check the highlighted fields.", fields);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        HandlerMethodValidationException.class, ServletRequestBindingException.class})
    ResponseEntity<ErrorBody> badRequest(Exception failure) {
        return response(HttpStatus.BAD_REQUEST, "Check the request format, dates and selected values.", Map.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ErrorBody> tooLarge() {
        return response(HttpStatus.BAD_REQUEST, "The maximum file size is 5 MB.", Map.of("file", "File is too large."));
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ErrorBody> unauthorized() {
        return response(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.", Map.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorBody> conflict() {
        return response(HttpStatus.CONFLICT, "This change conflicts with a saved record.", Map.of());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorBody> expected(ResponseStatusException failure) {
        return ResponseEntity.status(failure.getStatusCode())
            .body(new ErrorBody(failure.getStatusCode().value(), "The request could not be completed.", Map.of()));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorBody> unexpected(Exception failure) {
        LoggerFactory.getLogger(ApiErrors.class).error("API request failed ({})", failure.getClass().getSimpleName());
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed. Try again.", Map.of());
    }

    private ResponseEntity<ErrorBody> response(HttpStatus status, String message, Map<String, String> fields) {
        return ResponseEntity.status(status).body(new ErrorBody(status.value(), message, fields));
    }
}
