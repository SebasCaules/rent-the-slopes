package ar.edu.itba.paw.webapp.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class JsonUtils {

    private JsonUtils() {}

    /**
     * Serializes a controlled, framework-known structure (Map, List of DTOs) to JSON.
     * The only checked exception Jackson can throw is JsonProcessingException, which is
     * structurally unreachable for our usage (no cycles, all fields serializable).
     * Centralizing the fallback keeps controllers free of try/catch noise.
     */
    public static String writeOrFallback(final ObjectMapper mapper, final Object value, final String fallback) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return fallback;
        }
    }
}
