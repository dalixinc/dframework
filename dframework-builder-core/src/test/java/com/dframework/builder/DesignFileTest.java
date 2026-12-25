package com.dframework.builder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DesignFileTest {

    @TempDir
    Path temp;

    @Test
    void everyExampleReadsBackAsWritten() throws Exception {
        for (CartridgeDesign example : Examples.all()) {
            String text = DesignFile.write(example);
            assertThat(DesignFile.read(text)).as(example.id()).isEqualTo(example);
            assertThat(DesignFile.write(DesignFile.read(text))).isEqualTo(text);
        }
    }

    @Test
    void anIconIsWrittenOnlyWhenItIsntTheDefault() throws Exception {
        assertThat(DesignFile.write(CartridgeDesign.blank())).doesNotContain("\"icon\"");
        CartridgeDesign searching = CartridgeDesign.blank().with("icon", "search");
        String written = DesignFile.write(searching);
        assertThat(written).contains("  \"icon\": \"search\",\n");
        assertThat(DesignFile.read(written)).isEqualTo(searching);
        assertThat(DesignFile.read(written).icon()).isEqualTo("search");
        assertThat(DesignFile.read(DesignFile.write(CartridgeDesign.blank())).icon())
                .isEqualTo(CartridgeDesign.DEFAULT_ICON);
    }

    @Test
    void writesOnlyWhatsSetAndAWidgetALine() {
        CartridgeDesign d = CartridgeDesign.blank().withWidgets(java.util.List.of(
                new Widget("title", WidgetKind.FIELD).with("label", "Title").with("check", "none"),
                new Widget("hood", WidgetKind.UNDER_THE_HOOD)));
        assertThat(DesignFile.write(d)).isEqualTo("""
                {
                  "format": 1,
                  "cartridge": "my-cartridge",
                  "name": "My Cartridge",
                  "group": "Built",
                  "widgets": [
                    {"id":"title","kind":"field","label":"Title"},
                    {"id":"hood","kind":"under-the-hood"}
                  ],
                  "connectors": []
                }
                """);
    }

    @Test
    void readsWhatPeopleWriteByHand() throws Exception {
        CartridgeDesign d = DesignFile.read("""
                // A hand-written one
                {"format": 1, "cartridge": "hello", "name": "Hello",
                 "widgets": [{"id": "on", "kind": "switch", "on": true},],}
                """);
        assertThat(d.group()).isEqualTo("Built");
        assertThat(d.widgets().getFirst().isOn("on")).isTrue();
        assertThat(d.connectors()).isEmpty();
    }

    @Test
    void saysPlainlyWhatsWrong() {
        assertThatThrownBy(() -> DesignFile.read("[]")).hasMessageContaining("one JSON object");
        assertThatThrownBy(() -> DesignFile.read("{\"cartridge\": \"a\"}")).hasMessageContaining("has no \"format\"");
        assertThatThrownBy(() -> DesignFile.read("{\"format\": 2, \"cartridge\": \"a\", \"name\": \"A\"}"))
                .hasMessageContaining("format 2").hasMessageContaining("newer DFramework");
        assertThatThrownBy(() -> DesignFile.read("{\"format\": 1, \"name\": \"A\"}"))
                .hasMessage("The Cartridge has no \"cartridge\".");
        assertThatThrownBy(() -> DesignFile.read("""
                {"format": 1, "cartridge": "a", "name": "A", "widgets": [{"id": "x", "kind": "slider"}]}"""))
                .hasMessageContaining("Widget x is a \"slider\", which isn't a kind of widget");
        assertThatThrownBy(() -> DesignFile.read("""
                {"format": 1, "cartridge": "a", "name": "A", "widgets": [{"id": "x", "kind": "table", "rows": "3"}]}"""))
                .hasMessage("Widget x has a \"rows\", which it doesn't take. It can have label, search.");
        assertThatThrownBy(() -> DesignFile.read("{\"format\": 1, \"cartridge\": \"a\", \"name\": \"A\", \"colour\": 1}"))
                .hasMessageContaining("has no \"colour\"");
        assertThatThrownBy(() -> DesignFile.read("{\"format\": 1,")).hasMessageStartingWith("This isn't a Cartridge file:");
    }

    @Test
    void theUserGuidesExampleReadsAndIsReady() throws Exception {
        String guide = Files.readString(Path.of("..", "docs", "USER_GUIDE.md"));
        int chapter = guide.indexOf("## 31. Cartridge Builder");
        assertThat(chapter).as("the guide's chapter").isPositive();
        int start = guide.indexOf("```json\n", chapter) + "```json\n".length();
        String json = guide.substring(start, guide.indexOf("```", start));
        CartridgeDesign example = DesignFile.read(json);
        assertThat(example.id()).isEqualTo("book-finder");
        assertThat(DesignCheck.problems(example)).isEmpty();
        assertThat(DesignFile.write(example)).isEqualTo(json);
    }

    @Test
    void savesAllAtOnceAndLeavesNothingBehind() throws Exception {
        Path file = temp.resolve("deep/folder/book-finder.json");
        DesignFile.save(Examples.bookFinder(), file);
        DesignFile.save(Examples.bookFinder(), file);
        assertThat(DesignFile.read(file)).isEqualTo(Examples.bookFinder());
        try (var files = Files.list(file.getParent())) {
            assertThat(files).containsExactly(file);
        }
    }
}
