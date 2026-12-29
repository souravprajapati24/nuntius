package com.nuntius.platform.error;


import java.util.List;

public record ApiProblem(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        String code,
        List<FieldViolation> fields) {
}