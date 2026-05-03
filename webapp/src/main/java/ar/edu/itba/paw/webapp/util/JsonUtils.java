package ar.edu.itba.paw.webapp.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class JsonUtils {

    private static final Logger LOGGER = LoggerFactory.getLogger(JsonUtils.class);

    private JsonUtils() {}

    /**
     * Serializes a controlled, framework-known structure (Map, List of DTOs) to JSON.
     * The only checked exception Jackson can throw is JsonProcessingException, which is
     * structurally unreachable for our usage (no cycles, all fields serializable).
     * Centralizing the fallback keeps controllers free of try/catch noise. The exception
     * is logged at WARN so any structural regression surfaces in operational logs.
     */
    public static String writeOrFallback(final ObjectMapper mapper, final Object value, final String fallback) {
        try {
            return mapper.writeValueAsString(value);
        } catch (final JsonProcessingException e) {
            LOGGER.warn("JSON serialization failed; using fallback. valueType={}",
                    value != null ? value.getClass().getName() : "null", e);
            return fallback;
        }
    }
}
