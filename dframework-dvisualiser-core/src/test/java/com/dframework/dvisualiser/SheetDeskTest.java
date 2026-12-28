package com.dframework.dvisualiser;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.dvisualiser.SheetDesk.Unsaved;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** New, Open, Save and Save As, with a person's answers given for them. */
class SheetDeskTest {

    @TempDir
    Path folder;

    private final Sheet sheet = new Sheet();
    private final List<String> said = new ArrayList<>();
    private Path answer;
    private Unsaved unsaved = Unsaved.CANCEL;
    private SheetDesk desk;

    @BeforeEach
    void open() {
        sheet.add("y = x^2");
        desk = new SheetDesk(sheet, new SheetDesk.Asks() {
            @Override
            public Path open() {
                return answer;
            }

            @Override
            public Path saveAs(String name, Path from) {
                said.add("save as " + name);
                return answer;
            }

            @Override
            public Unsaved unsaved(String name) {
                said.add("unsaved " + name);
                return unsaved;
            }

            @Override
            public void problem(String title, String why) {
                said.add(title + ": " + why);
            }
        });
    }

    private Path file(String name, String text) throws Exception {
        return Files.writeString(folder.resolve(name), text);
    }

    @Test
    void whatIsSavedOpensAsItWas() {
        sheet.lines().get(0).setText("y = a*x\u00b2 + \"");
        Sheet.Line hidden = sheet.add("y = m*x", 5);
        hidden.setShown(false);
        sheet.add("  ");
        sheet.setLetter("m", "pi/4");
        sheet.x().set("-2pi", "2pi");
        sheet.y().set("", "3");
        answer = folder.resolve("mine.dvis");
        assertThat(desk.save()).isTrue();
        assertThat(desk.isChanged()).isFalse();
        assertThat(desk.title()).isEqualTo("mine.dvis - DVisualiser");

        assertThat(desk.startNew()).isTrue();
        assertThat(sheet.lines()).singleElement().satisfies(line -> assertThat(line.text()).isEmpty());
        assertThat(sheet.x().from()).isEmpty();
        assertThat(desk.title()).isEqualTo("DVisualiser");

        assertThat(desk.open()).isTrue();
        assertThat(sheet.lines()).extracting(Sheet.Line::text).containsExactly("y = a*x\u00b2 + \"", "y = m*x");
        assertThat(sheet.lines().get(1).colour()).isEqualTo(5);
        assertThat(sheet.lines()).extracting(Sheet.Line::isShown).containsExactly(true, false);
        assertThat(sheet.letterText("m")).isEqualTo("pi/4");
        assertThat(sheet.x().to()).isEqualTo("2pi");
        assertThat(sheet.y().problem()).isNotEmpty();
        assertThat(desk.isChanged()).isFalse();
        assertThat(folder).isDirectoryContaining(path -> path.endsWith("mine.dvis"));
        assertThat(folder.toFile().list()).as("nothing left beside it").hasSize(1);
        assertThat(said).containsExactly("save as Untitled.dvis");
    }

    @Test
    void asksBeforeLosingChanges() {
        assertThat(desk.mayLeave()).as("only what it started with").isTrue();
        sheet.add("");
        assertThat(desk.isChanged()).as("nothing typed").isFalse();
        sheet.lines().get(1).setText("y = 2x");
        assertThat(desk.title()).isEqualTo("Untitled, not saved - DVisualiser");
        assertThat(desk.startNew()).isFalse();
        assertThat(sheet.lines()).hasSize(2);
        unsaved = Unsaved.SAVE;
        assertThat(desk.mayLeave()).as("no file was chosen").isFalse();
        answer = folder.resolve("mine.dvis");
        assertThat(desk.mayLeave()).isTrue();
        assertThat(answer).exists();
        sheet.setLetter("a", "2");
        assertThat(desk.isChanged()).as("no equation has it").isFalse();
        sheet.x().set("0", "1");
        unsaved = Unsaved.DISCARD;
        assertThat(desk.startNew()).isTrue();
        assertThat(sheet.lines()).hasSize(1);
    }

    @Test
    void aFileThatCannotBeReadLeavesWhatIsOpen() throws Exception {
        for (Path bad : List.of(file("a.dvis", "hello"), file("b.dvis", "{}"), file("c.dvis", "[1]"),
                file("d.dvis", "{\"dvisualiser\": 1, \"equations\": [{\"text\": 3}]}"),
                file("e.dvis", "{\"dvisualiser\": 2}"), folder.resolve("gone.dvis"))) {
            answer = bad;
            assertThat(desk.open()).as(bad.toString()).isFalse();
        }
        Files.write(folder.resolve("f.dvis"), new byte[] {(byte) 0xFF, (byte) 0xFE, 0});
        answer = folder.resolve("f.dvis");
        assertThat(desk.open()).isFalse();
        assertThat(said).containsExactly("Can't Open a.dvis: It isn't a DVisualiser file.",
                "Can't Open b.dvis: It isn't a DVisualiser file.", "Can't Open c.dvis: It isn't a DVisualiser file.",
                "Can't Open d.dvis: Part of it is missing or damaged.",
                "Can't Open e.dvis: It's from a newer DVisualiser than this one.",
                "Can't Open gone.dvis: The file or its folder isn't there.",
                "Can't Open f.dvis: It isn't a DVisualiser file.");
        assertThat(sheet.lines()).extracting(Sheet.Line::text).containsExactly("y = x^2");
        assertThat(desk.title()).isEqualTo("DVisualiser");
        answer = folder.resolve("nowhere").resolve("g.dvis");
        assertThat(desk.saveAs()).isFalse();
        assertThat(said.get(said.size() - 1)).isEqualTo("Can't Save g.dvis: The file or its folder isn't there.");
    }

    @Test
    void namesHaveTheEnding() {
        assertThat(SheetDesk.named("mine")).isEqualTo("mine.dvis");
        assertThat(SheetDesk.named("mine.DVIS")).isEqualTo("mine.DVIS");
        assertThat(SheetDesk.named("v1.2")).isEqualTo("v1.2.dvis");
    }
}
