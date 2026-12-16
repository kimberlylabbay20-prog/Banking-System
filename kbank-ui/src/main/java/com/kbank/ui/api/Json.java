package com.kbank.ui.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;

/**
 * Single shared Jackson {@link ObjectMapper}. Keeps all (de)serialization in
 * one place so the UI classes never touch JSON directly.
 */
public final class Json {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE);

    private Json() {
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }

    public static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to serialize request payload.", e);
        }
    }

    public static <T> T read(String json, Class<T> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (IOException e) {
            throw new ApiException(-1, "The server returned an unexpected response format.");
        }
    }

    public static <T> T read(String json, TypeReference<T> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (IOException e) {
            throw new ApiException(-1, "The server returned an unexpected response format.");
        }
    }

    /**
     * Extracts the {@code "message"} field from an error body when present.
     * Returns {@code null} for anything that is not a JSON object - never
     * throws.
     */
    public static String messageOf(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            var node = MAPPER.readTree(body);
            if (node != null && node.isObject()) {
                var message = node.path("message");
                if (message.isTextual() && !message.asText().isBlank()) {
                    return message.asText();
                }
            }
        } catch (IOException ignored) {
            // Non-JSON body: treat as having no message.
        }
        return null;
    }
}