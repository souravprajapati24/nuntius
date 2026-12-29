package com.nuntius.notification;


import com.nuntius.platform.Hashing;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RequestHasher {

    private final ObjectMapper canonicalMapper;

    public RequestHasher() {
        this.canonicalMapper = JsonMapper.builder()
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .build();
    }

    public String hash(CreateNotificationRequest request) {
        try {
            JsonNode tree = canonicalMapper.valueToTree(request);
            Object generic = canonicalMapper.treeToValue(tree, Object.class);
            return Hashing.sha256Hex(canonicalMapper.writeValueAsString(generic));
        } catch (JacksonException e) {
            throw new IllegalStateException("Could not canonicalize the request body", e);
        }
    }
}