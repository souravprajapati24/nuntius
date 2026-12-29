package com.nuntius.platform.error;

import java.util.List;
import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String title;
    private final List<FieldViolation> fields;

    public ApiException(HttpStatus status, String code, String title, String detail, List<FieldViolation> fields) {
        super(detail);
        this.status = status;
        this.code = code;
        this.title = title;
        this.fields = fields == null ? List.of() : List.copyOf(fields);
    }

    public static ApiException validation(List<FieldViolation> fields) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed",
                "The request is not valid.", fields);
    }

    public static ApiException unauthenticated() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Unauthenticated",
                "Missing, invalid or revoked API key.", null);
    }

    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Forbidden",
                "This API key is not allowed to use this endpoint.", null);
    }

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Not found",
                "The requested resource does not exist.", null);
    }

    public static ApiException conflict(String code, String title, String detail) {
        return new ApiException(HttpStatus.CONFLICT, code, title, detail, null);
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    public String title() {
        return title;
    }

    public List<FieldViolation> fields() {
        return fields;
    }
}