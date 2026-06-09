package ar.edu.itba.paw.persistence;

import javax.persistence.Query;
import java.util.LinkedHashMap;
import java.util.Map;

final class ParamMap {
    private final Map<String, Object> map = new LinkedHashMap<>();
    private int counter = 1;

    String add(final Object value) {
        final String name = "p" + counter++;
        map.put(name, value);
        return ":" + name;
    }

    void bind(final Query query) {
        map.forEach(query::setParameter);
    }
}
