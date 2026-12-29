package com.nuntius.notification;

import com.nuntius.auth.ApiPrincipal;
import com.nuntius.auth.AuthAttributes;
import com.nuntius.auth.RequiredRole;
import com.nuntius.auth.Role;
import com.nuntius.platform.AppRole;
import com.nuntius.platform.ConditionalOnAppRole;
import com.nuntius.platform.error.ApiException;
import com.nuntius.platform.error.ApiProblem;
import com.nuntius.platform.error.FieldViolation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@ConditionalOnAppRole(AppRole.API)
@Tag(name = "Notifications")
public class NotificationController {

    private final CreateRequestValidator validator;
    private final RequestHasher hasher;
    private final NotificationService service;

    public NotificationController(CreateRequestValidator validator, RequestHasher hasher, NotificationService service) {
        this.validator = validator;
        this.hasher = hasher;
        this.service = service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @RequiredRole(Role.CLIENT)
    @Operation(
            summary = "Create a notification",
            description = "Stores the notification durably and returns immediately with status ACCEPTED. "
                    + "No provider is called before the response. Requires an Idempotency-Key header.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "202", description = "Accepted")
    @ApiResponse(responseCode = "400", description = "Validation error (fields are named)",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "401", description = "Missing, invalid or revoked key",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "403", description = "Key role not allowed",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "409", description = "Idempotency key already used",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "503", description = "Database unavailable; nothing was accepted",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    public ResponseEntity<CreateNotificationResponse> create(
            @Parameter(hidden = true)
            @RequestAttribute(AuthAttributes.PRINCIPAL) ApiPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false)
            String idempotencyKey,
            @RequestBody(required = false)
            CreateNotificationRequest request) {

        List<FieldViolation> violations = validator.validate(idempotencyKey, request);

        if (!violations.isEmpty()) {
            throw ApiException.validation(violations);
        }
        String requestHash = hasher.hash(request);
        NotificationService.CreateResult result =
                service.create(principal, idempotencyKey, requestHash, request);
        ResponseEntity.BodyBuilder response =
                ResponseEntity.status(HttpStatus.ACCEPTED);
        if (result.replayed()) {
            response.header("Idempotent-Replayed", "true");
        }
        return response.body(result.response());
    }

    @GetMapping("/{id}")
    @RequiredRole(Role.CLIENT)
    @Operation(
            summary = "Get notification status and attempt history",
            description = "Overall status, per-channel state and every attempt. PROVIDER_ACCEPTED is not proof of inbox arrival. "
                    + "Another client's notification returns 404.",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Status")
    @ApiResponse(responseCode = "401", description = "Missing, invalid or revoked key",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "403", description = "Key role not allowed",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    @ApiResponse(responseCode = "404", description = "Unknown id or another client's notification",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class)))
    public NotificationStatusResponse get(
            @Parameter(hidden = true) @RequestAttribute(AuthAttributes.PRINCIPAL) ApiPrincipal principal,
            @PathVariable("id") UUID id) {
        return service.get(principal, id);
    }
}
