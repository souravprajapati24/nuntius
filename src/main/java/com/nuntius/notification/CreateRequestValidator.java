package com.nuntius.notification;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;


import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.nuntius.platform.domain.Channel;
import com.nuntius.platform.domain.Priority;
import com.nuntius.platform.error.FieldViolation;
import org.springframework.stereotype.Component;

@Component
public class CreateRequestValidator {

    static final int MAX_DATA_BYTES = 32 * 1024;

    private static final Pattern EVENT_TYPE = Pattern.compile("[A-Za-z0-9_.-]{1,64}");
    private static final Pattern TEMPLATE_ID = Pattern.compile("[A-Za-z0-9_.-]{1,128}");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final ObjectMapper mapper;

    public CreateRequestValidator(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public List<FieldViolation> validate(String idempotencyKey, CreateNotificationRequest request) {
        List<FieldViolation> violations = new ArrayList<>();

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            violations.add(new FieldViolation("Idempotency-Key", "header is required"));
        } else if (idempotencyKey.length() > 255) {
            violations.add(new FieldViolation("Idempotency-Key", "must be at most 255 characters"));
        }

        if (request == null) {
            violations.add(new FieldViolation("body", "request body is required"));
            return violations;
        }

        requireText(violations, "eventId", request.eventId(), 128);
        if (isBlank(request.eventType())) {
            violations.add(new FieldViolation("eventType", "is required"));
        } else if (!EVENT_TYPE.matcher(request.eventType()).matches()) {
            violations.add(new FieldViolation("eventType", "must match [A-Za-z0-9_.-]{1,64}"));
        }
        requireText(violations, "recipientId", request.recipientId(), 128);

        if (isBlank(request.priority())) {
            violations.add(new FieldViolation("priority", "is required"));
        } else if (!Priority.isValid(request.priority())) {
            violations.add(new FieldViolation("priority", "must be one of CRITICAL, HIGH, NORMAL, LOW"));
        }

        Set<Channel> requested = validateChannels(violations, request.channels());
        CreateNotificationRequest.Destinations destinations = request.destinations();
        if (requested.contains(Channel.EMAIL)) {
            validateEmail(violations, destinations == null ? null : destinations.email());
        }
        if (requested.contains(Channel.WEBHOOK)) {
            validateWebhookUrl(violations, destinations == null ? null : destinations.webhookUrl());
        }

        if (isBlank(request.templateId())) {
            violations.add(new FieldViolation("templateId", "is required"));
        } else if (!TEMPLATE_ID.matcher(request.templateId()).matches()) {
            violations.add(new FieldViolation("templateId", "must match [A-Za-z0-9_.-]{1,128}"));
        }

        validateData(violations, request.data());
        return violations;
    }

    private Set<Channel> validateChannels(List<FieldViolation> violations, List<String> channels) {
        Set<Channel> requested = EnumSet.noneOf(Channel.class);
        if (channels == null || channels.isEmpty()) {
            violations.add(new FieldViolation("channels", "at least one channel is required"));
            return requested;
        }
        Set<String> seen = new HashSet<>();
        boolean duplicate = false;
        for (int i = 0; i < channels.size(); i++) {
            String value = channels.get(i);
            if (!Channel.isValid(value)) {
                violations.add(new FieldViolation("channels[" + i + "]", "must be one of EMAIL, WEBHOOK"));
                continue;
            }
            if (!seen.add(value)) {
                duplicate = true;
            }
            requested.add(Channel.valueOf(value));
        }
        if (duplicate) {
            violations.add(new FieldViolation("channels", "must not contain duplicates"));
        }
        return requested;
    }

    private void validateEmail(List<FieldViolation> violations, String email) {
        if (isBlank(email)) {
            violations.add(new FieldViolation("destinations.email", "is required when EMAIL is requested"));
        } else if (email.length() > 254 || !EMAIL.matcher(email).matches()) {
            violations.add(new FieldViolation("destinations.email", "must be a valid email address"));
        }
    }

    private void validateWebhookUrl(List<FieldViolation> violations, String url) {
        String field = "destinations.webhookUrl";
        if (isBlank(url)) {
            violations.add(new FieldViolation(field, "is required when WEBHOOK is requested"));
            return;
        }
        if (url.length() > 2048) {
            violations.add(new FieldViolation(field, "must be at most 2048 characters"));
            return;
        }
        try {
            URI uri = new URI(url);
            boolean https = uri.isAbsolute() && "https".equalsIgnoreCase(uri.getScheme());
            boolean hasHost = uri.getHost() != null && !uri.getHost().isBlank();
            if (!https || !hasHost) {
                violations.add(new FieldViolation(field, "must be an absolute https URL"));
            }
        } catch (URISyntaxException e) {
            violations.add(new FieldViolation(field, "must be an absolute https URL"));
        }
    }

    private void validateData(List<FieldViolation> violations, JsonNode data) {
        if (data == null || data.isNull()) {
            return;
        }
        if (!data.isObject()) {
            violations.add(new FieldViolation("data", "must be a JSON object"));
            return;
        }
        try {
            if (mapper.writeValueAsBytes(data).length > MAX_DATA_BYTES) {
                violations.add(new FieldViolation("data", "must not exceed 32768 bytes when serialized"));
            }
        } catch (JacksonException e) {
            violations.add(new FieldViolation("data", "must be a valid JSON object"));
        }
    }

    private static void requireText(List<FieldViolation> violations, String field, String value, int maxLength) {
        if (isBlank(value)) {
            violations.add(new FieldViolation(field, "is required"));
        } else if (value.length() > maxLength) {
            violations.add(new FieldViolation(field, "must be at most " + maxLength + " characters"));
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
