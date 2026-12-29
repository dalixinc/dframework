package com.dframework.office.verba;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.office.verba.Editor.Effect;
import com.dframework.office.verba.Editor.Move;
import com.dframework.office.verba.ParaFormat.Mark;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** What keys and buttons do, and that the page is always set out as it would be from the start. */
class EditorTest {

    private static Editor with(String text) {
        return new Editor(Doc.of(text));
    }

    @Test
    void typesAndMoves() {
        Editor editor = with("");
        editor.type("One two");
        editor.enter();
        editor.type("three");
        assertThat(editor.doc().text()).isEqualTo("One two\nthree");
        editor.move(Move.WORD_LEFT, false, 100);
        assertThat(editor.caret()).isEqualTo(8);
        editor.move(Move.LEFT, false, 100);
        assertThat(editor.caret()).isEqualTo(7);
        editor.move(Move.WORD_LEFT, true, 100);
        assertThat(editor.copied().text()).isEqualTo("two");
        editor.type("2");
        assertThat(editor.doc().text()).isEqualTo("One 2\nthree");
        editor.undo();
        assertThat(editor.doc().text()).isEqualTo("One two\nthree");
        editor.move(Move.END, false, 100);
        editor.delete(false, true);
        assertThat(editor.doc().text()).isEqualTo("One two\n");
        editor.delete(true, false);
        assertThat(editor.doc().text()).isEqualTo("One two\n");
        editor.move(Move.START, false, 100);
        editor.delete(true, true);
        assertThat(editor.doc().text()).isEqualTo("two\n");
    }

    @Test
    void upAndDownKeepTheirPlaceAcross() {
        Editor editor = with("a long enough line\nab\nanother long line");
        editor.select(10, 10);
        editor.move(Move.DOWN, false, 100);
        assertThat(editor.caret()).isEqualTo(21);
        editor.move(Move.DOWN, false, 100);
        assertThat(editor.caret()).isBetween(30, 34);
        editor.move(Move.UP, false, 100);
        editor.move(Move.UP, false, 100);
        assertThat(editor.caret()).isEqualTo(10);
    }

    @Test
    void aLetterWithItsAccentIsOneStep() {
        Editor editor = with("e\u0301x\uD83D\uDE00y");
        editor.move(Move.RIGHT, false, 100);
        assertThat(editor.caret()).isEqualTo(2);
        editor.move(Move.RIGHT, false, 100);
        editor.move(Move.RIGHT, false, 100);
        assertThat(editor.caret()).isEqualTo(5);
        editor.delete(false, false);
        assertThat(editor.doc().text()).isEqualTo("e\u0301xy");
    }

    @Test
    void buttonsTurnThingsOnAndOff() {
        Editor editor = with("some words here");
        editor.select(5, 10);
        editor.toggle(Effect.BOLD);
        assertThat(editor.now().look().bold()).isTrue();
        editor.select(0, 15);
        editor.toggle(Effect.BOLD);
        assertThat(editor.doc().paragraphs().getFirst().runs()).hasSize(1);
        assertThat(editor.now().look().bold()).isTrue();
        editor.toggle(Effect.BOLD);
        assertThat(editor.now().look().bold()).isFalse();
        editor.select(15, 15);
        editor.toggle(Effect.ITALIC);
        editor.type("!");
        assertThat(editor.doc().formatAt(16).italic()).isTrue();
        assertThat(editor.doc().formatAt(14).italic()).isNotEqualTo(true);
    }

    @Test
    void aHeadingCanBeMadeNotBold() {
        Editor editor = with("Title");
        editor.style(Style.HEADING_1);
        editor.selectAll();
        assertThat(editor.now().look().bold()).isTrue();
        editor.toggle(Effect.BOLD);
        assertThat(editor.now().look().bold()).isFalse();
        editor.plain();
        assertThat(editor.now().look().bold()).isTrue();
    }

    @Test
    void listsStartAndEnd() {
        Editor editor = with("one\ntwo\nthree");
        editor.select(0, 7);
        editor.list(Mark.NUMBER);
        assertThat(editor.doc().marks()).containsExactly("1.", "2.", "");
        editor.select(4, 4);
        editor.tab(false);
        assertThat(editor.doc().paragraphs().get(1).format().list().level()).isEqualTo(1);
        editor.tab(true);
        editor.delete(false, false);
        assertThat(editor.doc().marks()).containsExactly("1.", "", "");
        editor.selectAll();
        editor.list(Mark.BULLET);
        editor.list(Mark.BULLET);
        assertThat(editor.doc().marks()).containsExactly("", "", "");
    }

    @Test
    void linksOnlyGoToOrdinaryPlaces() throws DocException {
        Editor editor = with("see here now");
        editor.select(4, 8);
        editor.link("here", "example.com/a");
        assertThat(editor.link()).contains("https://example.com/a");
        editor.select(6, 6);
        editor.selectLink();
        assertThat(editor.copied().text()).isEqualTo("here");
        editor.link("here", "");
        assertThat(editor.link()).isEmpty();
        assertThatThrownBy(() -> editor.link("here", "javascript:alert(1)")).isInstanceOf(DocException.class);
        assertThatThrownBy(() -> editor.link("here", "file:///etc/passwd")).isInstanceOf(DocException.class);
        assertThat(Editor.address("me@example.com")).isEqualTo("mailto:me@example.com");
        assertThat(Editor.address("localhost:8600/x")).isEqualTo("https://localhost:8600/x");
    }

    @Test
    void picturesKeepTheirShape() throws DocException {
        Editor editor = with("before after");
        editor.select(7, 7);
        editor.insert(Samples.picture("png"));
        editor.select(7, 8);
        Run.Picture was = editor.picture().orElseThrow();
        editor.resize(was.width() / 2);
        Run.Picture now = editor.picture().orElseThrow();
        assertThat(now.width() / now.height()).isCloseTo(was.width() / was.height(), org.assertj.core.data.Offset.offset(0.01));
        PageLayout.Box box = editor.layout().picture(7).orElseThrow();
        editor.select(0, 0);
        editor.click(0, box.x() + 2, box.y() + 2, false);
        assertThat(editor.picture()).isPresent();
    }

    @Test
    void findsAndReplaces() {
        Editor editor = with("cat Cat concat cat");
        Finder words = new Finder("cat", false, true);
        assertThat(editor.find(words, true)).isTrue();
        editor.replace(words, "dog");
        assertThat(editor.doc().text()).isEqualTo("dog Cat concat cat");
        assertThat(editor.replaceAll(words, "dog")).isEqualTo(2);
        assertThat(editor.doc().text()).isEqualTo("dog dog concat dog");
        editor.undo();
        assertThat(editor.doc().text()).isEqualTo("dog Cat concat cat");
    }

    @Test
    void whatIsTypedCannotBeAPictureOrAControl() {
        Editor editor = with("");
        editor.type("a\uFFFC\u0000\u001Bb");
        assertThat(editor.doc().text()).isEqualTo("ab");
    }

    @Test
    void everyPlaceIsWhereItsCaretIs() throws DocException {
        Editor editor = new Editor(Samples.everything());
        PageLayout layout = editor.layout();
        for (int place = 0; place <= editor.doc().length(); place++) {
            PageLayout.Place caret = layout.caret(place);
            assertThat(caret.page()).isBetween(0, layout.pages() - 1);
            assertThat(layout.beside(place, true)).isGreaterThanOrEqualTo(Math.min(place + 1, editor.doc().length()));
            assertThat(layout.lineStart(place)).isLessThanOrEqualTo(place);
            // Clicking on the cursor puts it back, but for the space that a line ends with.
            int back = layout.at(caret.page(), caret.x(), caret.top() + caret.height() / 2);
            assertThat(Math.abs(layout.caret(back).x() - caret.x())).as("place %d", place).isLessThan(5);
        }
    }

    /** A page that's been typed on is the same as one that's opened. */
    @Test
    void thePagesAreAsTheyWouldBeFromTheStart() throws DocException {
        Editor editor = new Editor(Samples.pages(6));
        Random random = new Random(7);
        for (int i = 0; i < 300; i++) {
            int length = editor.doc().length();
            int at = random.nextInt(length + 1);
            editor.select(at, Math.min(length, at + (random.nextInt(4) == 0 ? random.nextInt(400) : 0)));
            switch (random.nextInt(9)) {
                case 0 -> editor.enter();
                case 1 -> editor.delete(random.nextBoolean(), random.nextBoolean());
                case 2 -> editor.toggle(Effect.values()[random.nextInt(4)]);
                case 3 -> editor.list(random.nextBoolean() ? Mark.NUMBER : Mark.BULLET);
                case 4 -> editor.undo();
                case 5 -> editor.style(Style.values()[random.nextInt(Style.values().length)]);
                default -> editor.type("some more words ");
            }
            if (i % 10 == 0) {
                assertThat(drawn(editor.layout())).isEqualTo(drawn(PageLayout.of(editor.doc(), null)));
            }
            editor.layout();
        }
    }

    private static List<String> drawn(PageLayout layout) {
        List<String> all = new ArrayList<>();
        for (int i = 0; i < layout.pages(); i++) {
            int page = i;
            layout.draw(i, new Pen() {
                @Override
                public void words(List<Word> words, Typeface face, Look look, double base) {
                    all.add(page + " " + words + face + look + base);
                }

                @Override
                public void box(double x, double y, double width, double height, int colour) {
                    all.add(page + " " + x + " " + y + " " + width + " " + height + " " + colour);
                }

                @Override
                public boolean picture(PictureData data, double x, double y, double width, double height) {
                    all.add(page + " picture " + x + " " + y + " " + width);
                    return true;
                }
            });
        }
        return all;
    }
}
