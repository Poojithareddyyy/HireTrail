package com.hiretrail.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class Problem extends RuntimeException {
    public final HttpStatus status;
    public final Map<String, String> fields;

    public Problem(HttpStatus status, String message) {
        this(status, message, Map.of());
    }

    private Problem(HttpStatus status, String message, Map<String, String> fields) {
        super(message);
        this.status = status;
        this.fields = fields;
    }

    public static Problem missing() {
        return new Problem(HttpStatus.NOT_FOUND, "This record could not be found.");
    }

    public static Problem field(String field, String message) {
        return new Problem(HttpStatus.BAD_REQUEST, message, Map.of(field, message));
    }

    public static Problem conflict(String message) {
        return new Problem(HttpStatus.CONFLICT, message);
    }
}
