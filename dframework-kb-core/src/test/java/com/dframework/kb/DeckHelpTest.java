package com.dframework.kb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** An App Deck's help: what's wrong with one is found, and a link out of the chapter is only words. */
class DeckHelpTest {

    private static final String GUIDE = "## 7. Ink\n\nPress <kbd>F1</kbd>. See [pens](#pens) and [**exporting**](#exporting-an-app-deck), or "
            + "[the map](ink/MAP.md).\n\n### Pens\n\n- [Elsewhere](#nowhere)\n\n| A | B |\n|---|---|\n| [pens](#pens) | [no](#no) |\n";

    private static DeckHelp help(String topics, String guide) {
        Map<String, String> files = Map.of("help.md", topics, "guide.md", guide);
        return new DeckHelp("Ink", file -> new ByteArrayInputStream(files.get(file).getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void aGoodOneHasNoProblems() {
        DeckHelp help = help("# Ink Help\n\n## Tools\n\n### Pen\n\nDraws. [More](guide#pens) or [again](#pen)\n", GUIDE);
        assertThat(help.title()).isEqualTo("Ink Help");
        assertThat(help.about()).isEqualTo("About Ink");
        assertThat(help.problems()).isEmpty();
        assertThat(help.pages()).containsEntry("title", "Ink Help").containsEntry("guideTitle", "User Guide").containsKeys("topics", "guide");
    }

    @Test
    void whatsWrongIsFound() {
        assertThat(help("# Pencil Help\n\n### Pen\n\nDraws.\n\n### Brush\n\n- [More](guide#brushes)\n\n### Ink\n\n[Where](#gone)\n",
                "## 7. Pencil\n").problems()).containsExactly("the help is called Pencil Help, not Ink Help",
                "the User Guide's chapter isn't Ink's", "Pen has no link to the User Guide",
                "Brush links to guide#brushes, which isn't there", "Ink links to #gone, which isn't there", "Ink has no link to the User Guide");
        assertThatThrownBy(() -> new DeckHelp("Ink", file -> null).topics()).hasMessage("Ink's help.md is missing");
    }

    @Test
    void aLinkOutOfTheChapterIsOnlyWords() {
        String chapter = help("", GUIDE).guide().blocks().toString();
        assertThat(chapter).contains("target=#pens", "exporting", "the map", "Elsewhere", "Press F1").doesNotContain("exporting-an-app-deck",
                "MAP.md", "#nowhere", "#no]");
    }
}
