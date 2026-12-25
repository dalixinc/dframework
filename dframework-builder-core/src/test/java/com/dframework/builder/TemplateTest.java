package com.dframework.builder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TemplateTest {

    private final Map<String, String> values = Map.of("title", "Tom & Jerry's", "n", "7");

    @Test
    void sqlSendsEachValueSeparately() {
        Template.Sql t = Template.sql("SELECT * FROM b WHERE t LIKE '%' || {title} || '%' AND id > {n} OR t = {title}",
                values::get);
        assertThat(t.sql()).isEqualTo("SELECT * FROM b WHERE t LIKE '%' || ? || '%' AND id > ? OR t = ?");
        assertThat(t.values()).containsExactly("Tom & Jerry's", "7", "Tom & Jerry's");
        assertThat(Template.names("{title} {n} {title} {env:X} {1x}")).containsExactly("title", "n");
    }

    @Test
    void findsANameInsideQuotes() {
        assertThat(Template.quotedName("SELECT '{title}'")).contains("title");
        assertThat(Template.quotedName("SELECT \"{n}\" FROM t")).contains("n");
        assertThat(Template.quotedName("SELECT '{', {title}, '}'")).isEmpty();
        assertThat(Template.quotedName("SELECT 'it''s', {title}")).isEmpty();
    }

    @Test
    void anAddressGetsSafeValues() {
        assertThat(Template.address("http://h/api/books?q={title}&n={n}", values::get))
                .isEqualTo("http://h/api/books?q=Tom%20%26%20Jerry%27s&n=7");
    }

    @Test
    void headersReadTheEnvironmentAndSayWhatsMissing() {
        Map<String, String> env = Map.of("SHOP_TOKEN", "s3cret");
        assertThat(Template.headers("Authorization: Bearer {env:SHOP_TOKEN}\nX-Title: {title}", values::get, env::get))
                .isEqualTo("Authorization: Bearer s3cret\nX-Title: Tom & Jerry's");
        assertThatThrownBy(() -> Template.headers("X-Key: {env:NOT_SET}", values::get, env::get))
                .hasMessage("The environment variable NOT_SET isn't set. Set it before DFramework starts, then try "
                        + "again.");
        assertThat(Template.environment("{env:A} {env:B} {c}")).containsExactly("A", "B");
    }

    @Test
    void textGoesInAsItIs() {
        assertThat(Template.text("{\"title\": \"{title}\", \"dollar\": \"$1\"}", values::get))
                .isEqualTo("{\"title\": \"Tom & Jerry's\", \"dollar\": \"$1\"}");
        assertThat(Template.sql("SELECT 1", values::get).values()).isEqualTo(List.of());
    }
}
