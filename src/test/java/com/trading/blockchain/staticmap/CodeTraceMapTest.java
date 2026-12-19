package com.trading.blockchain.staticmap;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Case TRACE-001：code-trace.json 與實際類別方法對齊、無孤兒中文。
 */
class CodeTraceMapTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @DisplayName("TRACE-001 methods exist and dictionaries have no orphans")
    void mapConsistent() throws Exception {
        JsonNode root = mapper.readTree(new ClassPathResource("static/code-trace.json").getInputStream());
        JsonNode methods = root.get("methods");
        JsonNode entries = root.get("entries");
        JsonNode traces = root.get("traces");

        Set<String> usedMethods = new HashSet<>();
        Set<String> usedEntries = new HashSet<>();

        Iterator<String> keys = traces.propertyNames().iterator();
        while (keys.hasNext()) {
            JsonNode t = traces.get(keys.next());
            JsonNode entry = t.get("entry");
            if (entry != null && !"NONE".equals(entry.path("kind").asText())) {
                String ek = entry.path("method").asText() + " " + entry.path("path").asText();
                usedEntries.add(ek);
                assertThat(entries.has(ek)).as("missing entry zh for %s", ek).isTrue();
            }
            for (JsonNode ref : t.withArray("chain")) {
                String r = ref.asText();
                usedMethods.add(r);
                assertThat(methods.has(r)).as("missing method zh for %s", r).isTrue();
                assertMethodExists(r);
            }
        }

        methods.propertyNames().iterator().forEachRemaining(m ->
                assertThat(usedMethods).as("orphan method zh %s", m).contains(m));
        entries.propertyNames().iterator().forEachRemaining(e ->
                assertThat(usedEntries).as("orphan entry zh %s", e).contains(e));
    }

    private static void assertMethodExists(String ref) throws Exception {
        int hash = ref.indexOf('#');
        Class<?> cls = Class.forName(ref.substring(0, hash));
        String name = ref.substring(hash + 1);
        boolean found = false;
        for (Method m : cls.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                found = true;
                break;
            }
        }
        assertThat(found).as("missing method %s", ref).isTrue();
    }
}
