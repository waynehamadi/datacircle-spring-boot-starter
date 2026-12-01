package dev.datacircle.spring.boot;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Reads the values of the API's JSON, as {@link Json} gives them, into the records' types. */
final class Values {

    private Values() {
    }

    static String text(Map<String, Object> object, String key) {
        return object.get(key) instanceof String text ? text : null;
    }

    static Integer whole(Map<String, Object> object, String key) {
        return object.get(key) instanceof BigDecimal number ? number.intValue() : null;
    }

    static int count(Map<String, Object> object, String key) {
        Integer value = whole(object, key);
        return value == null ? 0 : value;
    }

    static Double number(Map<String, Object> object, String key) {
        return object.get(key) instanceof BigDecimal number ? number.doubleValue() : null;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Object value, String what) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new DatacircleException("The Datacircle API answered " + what + " in a shape this client doesn't know.");
    }

    static Map<String, Object> objectOrNull(Object value, String what) {
        return value == null ? null : object(value, what);
    }

    static <T> List<T> list(Object value, String what, Function<Map<String, Object>, T> each) {
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> items)) {
            throw new DatacircleException("The Datacircle API answered " + what + " in a shape this client doesn't know.");
        }
        return items.stream().map(item -> each.apply(object(item, what))).toList();
    }

    static Map<String, Object> frozen(Map<String, Object> object) {
        return Collections.unmodifiableMap(object);
    }
}
