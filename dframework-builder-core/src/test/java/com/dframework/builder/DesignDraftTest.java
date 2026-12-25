package com.dframework.builder;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class DesignDraftTest {

    private static List<String> ids(DesignDraft d) {
        return d.design().widgets().stream().map(Widget::id).toList();
    }

    @Test
    void addsWidgetsWithNamesOfTheirOwn() {
        DesignDraft d = new DesignDraft();
        assertThat(d.add(WidgetKind.FIELD, 0)).isZero();
        assertThat(d.add(WidgetKind.FIELD, 99)).isEqualTo(1);
        assertThat(d.add(WidgetKind.HEADING, 0)).isZero();
        d.add(WidgetKind.UNDER_THE_HOOD, -1);
        assertThat(ids(d)).containsExactly("heading1", "field1", "field2", "hood1");
        d.remove(1);
        assertThat(d.add(WidgetKind.FIELD, 1)).isEqualTo(1);
        assertThat(ids(d)).containsExactly("heading1", "field1", "field2", "hood1");
    }

    @Test
    void movesAsADropBetweenWidgetsDoes() {
        DesignDraft d = new DesignDraft();
        for (int i = 0; i < 4; i++) {
            d.add(WidgetKind.TEXT, -1);
        }
        assertThat(d.move(0, 2)).isEqualTo(1);   // dropped between text2 and text3
        assertThat(ids(d)).containsExactly("text2", "text1", "text3", "text4");
        assertThat(d.move(3, 0)).isZero();
        assertThat(ids(d)).containsExactly("text4", "text2", "text1", "text3");
        assertThat(d.move(1, 99)).isEqualTo(3);
        assertThat(ids(d)).containsExactly("text4", "text1", "text3", "text2");
    }

    @Test
    void renamingAWidgetRenamesWhatUsesIt() {
        DesignDraft d = new DesignDraft(Examples.bookFinder());
        int title = ids(d).indexOf("title");
        int results = ids(d).indexOf("results");
        d.setWidget(title, "id", "name");
        d.setWidget(results, "id", "books2");
        CartridgeDesign after = d.design();
        assertThat(after.connector("books").orElseThrow().value("sql")).contains("'%' || {name} || '%'")
                .doesNotContain("{title}");
        assertThat(after.widget("find").orElseThrow().value("show")).isEqualTo("books2");
        assertThat(DesignCheck.problems(after)).isEmpty();
    }

    @Test
    void renamingAConnectorRenamesTheButtonsThatRunIt() {
        DesignDraft d = new DesignDraft(Examples.bookFinder());
        d.setConnector(0, "id", "shop");
        assertThat(d.design().widget("find").orElseThrow().value("connector")).isEqualTo("shop");
        assertThat(DesignCheck.problems(d.design())).isEmpty();
        assertThat(d.addConnector(ConnectorKind.REST)).isEqualTo(1);
        assertThat(d.design().connectors().get(1).id()).isEqualTo("request1");
        d.removeConnector(1);
        assertThat(d.design().connectors()).hasSize(1);
    }

    @Test
    void knowsWhenThereAreUnsavedChangesAndSaysWhenItChanges() {
        DesignDraft d = new DesignDraft();
        AtomicInteger told = new AtomicInteger();
        d.onChange(told::incrementAndGet);
        assertThat(d.isChanged()).isFalse();
        d.setCartridge("name", "My Cartridge");   // the same: no change
        assertThat(told).hasValue(0);
        d.setCartridge("name", "Shop");
        assertThat(d.isChanged()).isTrue();
        d.saved();
        assertThat(d.isChanged()).isFalse();
        d.replace(Examples.bookApi());
        assertThat(d.isChanged()).isFalse();
        assertThat(told).hasValue(3);
    }
}
