package com.dframework.core.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.dframework.core.audit.AuditLog;

class JsonTest {

    @Test
    void readsEveryKindOfValue() throws Exception {
        assertThat(Json.parse("{\"a\": [1, -2.5, 1e3, true, false, \"x\"], \"b\": {}, \"c\": []}"))
                .isEqualTo(Map.of("a", List.of(1L, -2.5, 1000.0, true, false, "x"), "b", Map.of(), "c", List.of()));
        assertThat(Json.parse(" null ")).isNull();
    }

    @Test
    void allowsCommentsAndALastComma() throws Exception {
        assertThat(Json.parse("""
                // at the top
                {
                  "url": "https://example.com", // not a comment inside quotes
                  "list": [1, 2,],
                }
                // at the end""")).isEqualTo(Map.of("url", "https://example.com", "list", List.of(1L, 2L)));
        assertThat(Json.parse("\uFEFF[]")).as("saved by Notepad").isEqualTo(List.of());
    }

    @Test
    void readsEscapes() throws Exception {
        assertThat(Json.parse("\"\\\"\\\\\\/\\n\\t\\u00e9\"")).isEqualTo("\"\\/\n\té");
    }

    @Test
    void keepsTheOrderWritten() throws Exception {
        assertThat(((Map<?, ?>) Json.parse("{\"z\":1,\"a\":2,\"m\":3}")).keySet().toString()).isEqualTo("[z, a, m]");
    }

    @Test
    void readsWhatTheAuditLogWrites() throws Exception {
        AuditLog log = AuditLog.inMemory();
        log.record("test", "say", Map.of("text", "a \"quote\", a \\ and a\nline"));
        assertThat(Json.parse(log.recent().get(0).toJson()).toString()).contains("a \"quote\", a \\ and a\nline");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "`{\"a\": 1,\n \"a\": 2}`   | Line 2, character 2: \"a\" is here twice",
            "`[1 2]`                    | Line 1, character 4: expected a comma or a ]",
            "`{\"a\": \"C:\\dir\"}`     | Line 1, character 11: a \\ here must be doubled: \\\\",
            "`[1]\n[2]`                 | Line 2, character 1: there's something after the end",
            "`{a: 1}`                   | Line 1, character 2: expected a name in double quotes",
            "`[007]`                    | Line 1, character 2: 007 isn't a number",
    })
    void saysWhatIsWrongAndWhere(String text, String problem) {
        assertThatThrownBy(() -> Json.parse(text)).isInstanceOf(JsonException.class).hasMessage(problem);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "{", "[", "[1", "{\"a\"", "{\"a\":", "{\"a\":1", "\"abc", "\"a\\", "\"\\u12", "tru", "-",
            "[,]", "// only a comment", "'a'", "\"a\nb\""})
    void neverCrashesOnBrokenText(String text) {
        assertThatThrownBy(() -> Json.parse(text)).isInstanceOf(JsonException.class);
    }

    @Test
    void refusesAbsurdNesting() {
        assertThatThrownBy(() -> Json.parse("[".repeat(100_000))).isInstanceOf(JsonException.class)
                .hasMessageContaining("too many brackets");
    }

    @Test
    void readsBackWhatItWrites() throws Exception {
        String text = "{\"a\":[1,-2.5,true,null,\"q\\\"b\\\\n\\n\\t\\u0001é\"],\"b\":{},\"c\":[]}";
        assertThat(Json.write(Json.parse(text))).isEqualTo(text);
        assertThatThrownBy(() -> Json.write(new Object())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Json.write(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }
}
