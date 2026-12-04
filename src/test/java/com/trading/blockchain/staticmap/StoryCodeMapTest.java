package com.trading.blockchain.staticmap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Case STORY-001：story-code.json（「重點程式」展開內容）與頁面、程式對齊。
 *
 * <p>【職責】防止教學說明漂移：方法改名或被刪，說明還留著卻指向不存在的程式。
 * <p>【技巧】三個方向都檢查：JSON 的 key 必須在 index.html 有 data-ref（不留孤兒）；
 * key 指向的類別方法必須真的存在（反射）；每筆必須有標題、程式片段與做法說明。
 * <p>【概念】純靜態檔＋反射，不啟動 Spring，屬單元層；對照 {@link CodeTraceMapTest}。
 */
class StoryCodeMapTest {

    private static final String PKG = "com.trading.blockchain.";
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @DisplayName("STORY-001 every snippet maps to a data-ref and an existing method, with full content")
    void snippetsConsistent() throws Exception {
        JsonNode snippets = mapper.readTree(new ClassPathResource("static/story-code.json").getInputStream())
                .get("snippets");
        String html = new String(new ClassPathResource("static/index.html").getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);

        assertThat(snippets).as("snippets object").isNotNull();
        assertThat(snippets.size()).as("at least one snippet").isGreaterThan(0);

        Iterator<String> keys = snippets.fieldNames();
        while (keys.hasNext()) {
            String ref = keys.next();
            JsonNode s = snippets.get(ref);

            assertThat(html).as("index.html has no data-ref for %s (orphan snippet)", ref)
                    .contains("data-ref=\"" + ref + "\"");
            assertMethodExists(ref);

            assertThat(s.path("title").asText()).as("title of %s", ref).isNotBlank();
            assertThat(s.path("code").isArray() && s.path("code").size() > 0)
                    .as("code lines of %s", ref).isTrue();
            assertThat(s.path("notes").isArray() && s.path("notes").size() > 0)
                    .as("notes of %s", ref).isTrue();
            for (JsonNode n : s.path("notes")) {
                assertThat(n.asText()).as("blank note in %s", ref).isNotBlank();
            }
        }
    }

    @Test
    @DisplayName("STORY-001 every data-ref used by story 1 (account/deposit/freeze) has a snippet")
    void firstStoryFullyCovered() throws Exception {
        JsonNode snippets = mapper.readTree(new ClassPathResource("static/story-code.json").getInputStream())
                .get("snippets");
        String html = new String(new ClassPathResource("static/index.html").getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        int start = html.indexOf("id=\"s1\"");
        int end = html.indexOf("id=\"s2\"");
        assertThat(start).as("story s1 exists").isGreaterThan(0);
        assertThat(end).as("story s2 exists").isGreaterThan(start);

        Matcher m = Pattern.compile("data-ref=\"([^\"]+)\"").matcher(html.substring(start, end));
        int found = 0;
        while (m.find()) {
            found++;
            assertThat(snippets.has(m.group(1))).as("story s1 data-ref %s has no snippet", m.group(1)).isTrue();
        }
        assertThat(found).as("s1 data-ref count").isGreaterThan(0);
    }

    private static void assertMethodExists(String ref) throws Exception {
        int hash = ref.indexOf('#');
        assertThat(hash).as("ref must be pkg.Class#method: %s", ref).isGreaterThan(0);
        Class<?> cls = Class.forName(PKG + ref.substring(0, hash));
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
