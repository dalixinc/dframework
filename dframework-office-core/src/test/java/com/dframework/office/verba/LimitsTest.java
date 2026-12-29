package com.dframework.office.verba;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.office.verba.DocFile.Kind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What DVerba saves, it can open. What it couldn't open, it doesn't save, and the old file stays. */
class LimitsTest {

    @TempDir
    Path folder;

    /** A picture whose file is this large. PNG readers pass over what's after its end, as they do in many cameras' files. */
    private static Run.Picture picture(int megabytes) throws DocException {
        byte[] small = Samples.file("png", 60, 40);
        byte[] large = new byte[megabytes << 20];
        System.arraycopy(small, 0, large, 0, small.length);
        return Run.Picture.fitted(PictureData.of(large), 400);
    }

    private static Doc with(Run.Picture picture, int times) {
        return new Doc(PageSetup.A4, Styles.USUAL, Collections.nCopies(times,
                new Paragraph(Style.NORMAL, ParaFormat.USUAL, List.of(picture), CharFormat.PLAIN)));
    }

    private List<String> files() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(each -> each.getFileName().toString()).toList();
        }
    }

    /** Three of 12 MB made 73 MB, which was more than it would open. */
    @Test
    void severalPhotosAreSavedAndOpened() throws IOException {
        Path file = folder.resolve("photos.rtf");
        Doc doc = with(picture(12), 3);
        DocFile.save(doc, file, TextForm.USUAL);
        assertThat(Files.size(file)).isGreaterThan(72 << 20);
        assertThat(DocFile.open(file).doc()).isEqualTo(doc);
    }

    @Test
    void aPictureThatsThereManyTimesIsInTheMemoryOnce() throws IOException {
        Path file = folder.resolve("logos.rtf");
        DocFile.save(with(picture(1), 3), file, TextForm.USUAL);
        List<PictureData> read = DocFile.open(file).doc().paragraphs().stream().map(each -> ((Run.Picture) each.runs().get(0)).data()).toList();
        assertThat(read).hasSize(3).allSatisfy(each -> assertThat(each).isSameAs(read.get(0)));
    }

    @Test
    void tooManyArentSavedAndTheOldFileStays() throws IOException {
        Path file = Files.writeString(folder.resolve("photos.rtf"), "{\\rtf1 as it was}");
        Doc doc = with(picture(24), 6);   // 290 MB
        assertThatThrownBy(() -> DocFile.save(doc, file, TextForm.USUAL)).isInstanceOf(DocException.class)
                .hasMessageContaining("too large to save").hasMessageContaining("256 MB").hasMessageContaining("Nothing has been changed");
        assertThat(file).hasContent("{\\rtf1 as it was}");
        assertThat(files()).containsExactly("photos.rtf");
        Path other = folder.resolve("new.rtf");
        assertThatThrownBy(() -> DocFile.save(doc, other, TextForm.USUAL)).isInstanceOf(DocException.class);
        assertThat(other).doesNotExist();
    }

    @Test
    void aPictureThatWouldBeTooMuchIsRefusedAsItsAdded() throws IOException {
        Doc one = with(picture(24), 1);
        Draft draft = new Draft(Doc.empty());
        for (int i = 0; i < 5; i++) {
            draft.put(one);
        }
        Doc before = draft.doc();
        assertThatThrownBy(() -> draft.put(one)).isInstanceOf(DocException.class).hasMessageContaining("isn't room").hasMessageContaining("256 MB");
        assertThat(draft.doc()).isSameAs(before);
        Path file = folder.resolve("full.rtf");
        DocFile.save(before, file, TextForm.USUAL);   // what was taken can be saved
        assertThat(DocFile.open(file).doc().text()).isEqualTo(before.text());
    }

    @Test
    void theLongestDocumentIsSavedAndOpenedAndALongerOneIsnt() throws IOException {
        Doc longest = Doc.of("abcde fgh\n".repeat(Doc.MOST_TEXT / 100).concat("x".repeat(Doc.MOST_TEXT - Doc.MOST_TEXT / 10)));
        Doc most = Doc.of("\n".repeat(Doc.MOST_PARAGRAPHS - 1));
        List<Doc> fit = new ArrayList<>(List.of(longest, most));
        for (Kind kind : Kind.values()) {
            Path file = folder.resolve("long" + kind.ending());
            for (Doc doc : fit) {
                DocFile.save(doc, file, TextForm.USUAL);
                assertThat(DocFile.open(file).doc().text().equals(doc.text())).isTrue();
            }
            byte[] was = Files.readAllBytes(file);
            for (Doc doc : List.of(longest.replace(0, 0, "x", CharFormat.PLAIN), most.replace(0, 0, "\n", CharFormat.PLAIN))) {
                assertThatThrownBy(() -> DocFile.save(doc, file, TextForm.USUAL)).isInstanceOf(DocException.class).hasMessageContaining("too long");
                assertThat(Files.readAllBytes(file)).isEqualTo(was);
            }
        }
        assertThatThrownBy(() -> new Draft(longest).put(Doc.of("xy"))).isInstanceOf(DocException.class).hasMessageContaining("too long");
        assertThatThrownBy(() -> new Draft(most).put(Doc.of("x\ny"))).isInstanceOf(DocException.class).hasMessageContaining("too long");
    }

    /** Lines within a paragraph are paragraphs of their own in a plain text file. */
    @Test
    void theLinesOfAFormattedDocumentCountInAPlainTextFile() {
        Doc lines = Doc.of("x").replace(0, 1, String.valueOf(Run.LINE).repeat(Doc.MOST_PARAGRAPHS), CharFormat.PLAIN.withBold(true));
        Path file = folder.resolve("lines.txt");
        assertThatThrownBy(() -> DocFile.save(lines, file, TextForm.USUAL)).isInstanceOf(DocException.class).hasMessageContaining("too long");
        assertThat(file).doesNotExist();
    }
}
