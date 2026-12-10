package org.orgkeep.token;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Copies claims into immutable plain Java values, so that an {@link OrgkeepToken} cannot change under the feet of the
 * caller who built it. Maps, collections, strings, numbers and booleans are kept; any other type is treated like a
 * missing value (null).
 */
final class Values {
    private Values() {
    }

    static Object normalise(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() instanceof CharSequence key) {
                    copy.put(key.toString(), normalise(entry.getValue()));
                }
            }
            return Collections.unmodifiableMap(copy);
        }
        if (value instanceof Collection<?> collection) {
            List<Object> copy = new ArrayList<>();
            for (Object item : collection) {
                copy.add(normalise(item));
            }
            return Collections.unmodifiableList(copy);
        }
        if (value instanceof CharSequence text) {
            return text.toString();
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> normaliseMap(Map<String, ?> claims) {
        if (claims == null) {
            return Map.of();
        }
        return (Map<String, Object>) normalise(claims);
    }
}
