package com.nuntius.notification;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.nuntius.auth.ApiPrincipal;
import com.nuntius.platform.UuidV7;
import com.nuntius.platform.domain.Channel;
import com.nuntius.platform.domain.DeliveryState;
import com.nuntius.platform.domain.OverallStatus;
import com.nuntius.platform.domain.Priority;
import com.nuntius.platform.error.ApiException;
import com.nuntius.template.OptOutLookup;
import com.nuntius.template.TemplateVersionResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class NotificationService {

    static final int DEFAULT_MAX_ATTEMPTS = 5;

    private final NotificationRepository repository;
    private final TemplateVersionResolver templates;
    private final OptOutLookup optOuts;
    private final ObjectMapper mapper;
    private final Clock clock;

    public record CreateResult(
            CreateNotificationResponse response,
            boolean replayed) {
    }

    public NotificationService(
            NotificationRepository repository,
            TemplateVersionResolver templates,
            OptOutLookup optOuts,
            ObjectMapper mapper,
            Clock clock) {
        this.repository = repository;
        this.templates = templates;
        this.optOuts = optOuts;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional
    public CreateResult create(
            ApiPrincipal principal, String idempotencyKey, String requestHash, CreateNotificationRequest request) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        UUID clientId = principal.clientId();
        Priority priority = Priority.valueOf(request.priority());
        List<Channel> channels = request.channels().stream().map(Channel::valueOf).toList();
        Set<Channel> optedOut = optOuts.optedOutChannels(clientId, request.recipientId(), EnumSet.copyOf(channels));

        List<NotificationRepository.NewDelivery> deliveries = new ArrayList<>();
        for (Channel channel : channels) {
            boolean skipped = optedOut.contains(channel);
            String destination = channel == Channel.EMAIL
                    ? request.destinations().email()
                    : request.destinations().webhookUrl();
            deliveries.add(new NotificationRepository.NewDelivery(
                    UuidV7.next(),
                    channel.name(),
                    destination,
                    templates.resolveLatestVersion(clientId, request.templateId(), channel),
                    (skipped ? DeliveryState.SKIPPED_OPT_OUT : DeliveryState.PENDING).name(),
                    DEFAULT_MAX_ATTEMPTS,
                    skipped ? now : null));
        }

        OverallStatus overall = OverallStatus.compute(
                deliveries.stream().map(d -> DeliveryState.valueOf(d.state())).toList());


        UUID notificationId = UuidV7.next();

        var inserted = repository.insertNotificationIfAbsent(
                new NotificationRepository.NewNotification(
                        notificationId, clientId, idempotencyKey, requestHash,
                        request.eventId(), request.eventType(), request.recipientId(),
                        priority.name(), request.templateId(),
                        toJson(normalizedData(request.data())),
                        toJson(request.destinations()),
                        overall.name(), now));

        if (inserted.isEmpty()) {
            var existing = repository.findByIdempotencyKey(clientId, idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException(
                            "Notification not found after idempotency conflict"));

            if (!existing.requestHash().equals(requestHash)) {
                throw ApiException.conflict(
                        "IDEMPOTENCY_KEY_REUSED",
                        "Idempotency key already used",
                        "This Idempotency-Key was already used by this client.");
            }

            return new CreateResult(
                    new CreateNotificationResponse(
                            existing.id(),
                            OverallStatus.ACCEPTED.name(),
                            existing.createdAt()),
                    true);
        }

        for (NotificationRepository.NewDelivery delivery : deliveries) {
            repository.insertDelivery(notificationId, delivery, now);

            if (DeliveryState.PENDING.name().equals(delivery.state())) {
                repository.insertOutbox(
                        delivery.id(), delivery.channel(), priority.rank(), now);
            }
        }

        return new CreateResult(
                new CreateNotificationResponse(
                        notificationId, OverallStatus.ACCEPTED.name(), now),
                false);

    }

    @Transactional(readOnly = true)
    public NotificationStatusResponse get(ApiPrincipal principal, UUID notificationId) {
        NotificationRepository.NotificationRow notification = repository.findNotification(notificationId, principal.clientId())
                .orElseThrow(ApiException::notFound);
        List<NotificationRepository.DeliveryRow> deliveries = repository.findDeliveries(notificationId);

        Map<UUID, List<NotificationStatusResponse.AttemptView>> attemptsByDelivery = Map.of();
        if (!deliveries.isEmpty()) {
            List<UUID> ids = deliveries.stream().map(NotificationRepository.DeliveryRow::id).toList();
            attemptsByDelivery = repository.findAttempts(ids).stream().collect(Collectors.groupingBy(
                    NotificationRepository.AttemptRow::deliveryId,
                    Collectors.mapping(NotificationService::toView, Collectors.toList())));
        }

        Map<UUID, List<NotificationStatusResponse.AttemptView>> attempts = attemptsByDelivery;
        List<NotificationStatusResponse.DeliveryView> views = deliveries.stream()
                .map(d -> new NotificationStatusResponse.DeliveryView(
                        d.channel(),
                        d.state(),
                        d.attemptCount(),
                        d.templateVersion(),
                        d.lastErrorClass(),
                        attempts.getOrDefault(d.id(), List.of())))
                .toList();

        return new NotificationStatusResponse(
                notification.id(),
                notification.eventId(),
                notification.eventType(),
                notification.recipientId(),
                notification.priority(),
                notification.overallStatus(),
                notification.createdAt(),
                views);
    }

    private static NotificationStatusResponse.AttemptView toView(NotificationRepository.AttemptRow a) {
        return new NotificationStatusResponse.AttemptView(
                a.attemptNo(), a.startedAt(), a.finishedAt(), a.outcome(),
                a.providerStatus(), a.providerResponse(), a.latencyMs());
    }

    private JsonNode normalizedData(JsonNode data) {
        return data == null || data.isNull() ? mapper.createObjectNode() : data;
    }

    private String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JacksonException e) {
            throw new IllegalStateException("Could not serialize request content", e);
        }
    }
}
