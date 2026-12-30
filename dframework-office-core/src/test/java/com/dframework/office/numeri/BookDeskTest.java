package com.dframework.office.numeri;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.office.answers.BookAnswers;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What the File menu does, and what it asks first. */
class BookDeskTest {

    @TempDir
    Path folder;
    private final BookAnswers answers = new BookAnswers();
    private BookDesk desk;

    @BeforeEach
    void open() {
        desk = new BookDesk(answers, new Recent(null));
    }

    private void put(String place, String text) {
        desk.shown().editor().goTo(place);
        assertThat(desk.type(text)).isTrue();
    }

    private String shown(String place) {
        BookEditor editor = desk.shown().editor();
        editor.goTo(place);
        return editor.book().shown(editor.sheet(), editor.row(), editor.column(), editor.marks());
    }

    private Path csv(String text) throws Exception {
        return Files.writeString(folder.resolve("in.csv"), text);
    }

    @Test
    void savingAndOpeningAgain() {
        put("A1", "=1/4");
        assertThat(desk.shown().unsaved()).isTrue();
        Path file = folder.resolve("a.ods");
        answers.files.add(file);
        assertThat(desk.save()).isTrue();
        assertThat(desk.shown().unsaved()).isFalse();
        desk.close(desk.shown());
        assertThat(desk.shown().name()).isEqualTo("Untitled 2");
        desk.open(file);
        assertThat(desk.tabs()).hasSize(1);
        assertThat(shown("A1")).isEqualTo("0.25");
        desk.startNew();
        desk.open(file);
        assertThat(desk.tabs()).hasSize(2);
        assertThat(desk.shown().name()).isEqualTo("a.ods");
    }

    @Test
    void closingAsksAboutWhatIsntSaved() {
        put("A1", "1");
        answers.choices.add(2);
        assertThat(desk.mayLeave()).isFalse();
        answers.choices.add(1);
        assertThat(desk.mayLeave()).isTrue();
        answers.choices.add(0);   // and then no name is given
        assertThat(desk.close(desk.shown())).isFalse();
        assertThat(shown("A1")).isEqualTo("1");
    }

    @Test
    void aFileThatAnotherProgramChanged() throws Exception {
        Path file = folder.resolve("a.ods");
        answers.files.add(file);
        put("A1", "1");
        desk.save();
        Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000));
        put("A1", "2");
        byte[] was = Files.readAllBytes(file);
        answers.choices.add(1);
        assertThat(desk.save()).isFalse();
        assertThat(Files.readAllBytes(file)).isEqualTo(was);
        answers.choices.add(0);
        assertThat(desk.save()).isTrue();
    }

    @Test
    void openingCsvAsksHow() throws Exception {
        Path file = csv("code;n\n00123;1,5\n");
        answers.csv = guess -> null;
        desk.open(file);
        assertThat(desk.shown().file()).isNull();
        answers.csv = guess -> guess.with(Marks.COMMA);
        desk.open(file);
        assertThat(shown("A2")).isEqualTo("00123");
        assertThat(desk.shown().editor().book().value(0, 1, 1)).isInstanceOf(Value.Number.class);
        // It's saved as it came.
        put("A2", "00124");
        assertThat(desk.save()).isTrue();
        assertThat(Files.readString(file)).isEqualTo("code;n\n00124;1,5\n");
    }

    @Test
    void savingCsvSaysWhatItLosesAndOnlyOnce() throws Exception {
        put("A1", "2");
        put("B1", "=A1*2");
        Path file = folder.resolve("out.csv");
        answers.files.add(file);
        answers.choices.add(1);
        assertThat(desk.saveAs()).isTrue();
        assertThat(Files.readString(file)).isEqualTo("2,4\r\n");
        put("A1", "3");
        assertThat(desk.save()).isTrue();
        // Another sheet would replace this one in the file, so that's asked about.
        desk.shown().editor().addSheet();
        put("A1", "other");
        answers.choices.add(2);
        assertThat(desk.save()).isFalse();
        assertThat(Files.readString(file)).isEqualTo("3,6\r\n");
    }

    @Test
    void textThatCouldBeRunIsShownAndSavedUnchangedUnlessAsked() throws Exception {
        Path file = csv("=1+1,-5,@x,fine\n");
        desk.open(file);
        put("E1", "new");
        answers.choices.add(0);
        assertThat(desk.save()).isTrue();
        assertThat(answers.said).anySatisfy(each -> assertThat(each).contains("A1, C1").doesNotContain("B1"));
        assertThat(Files.readString(file)).isEqualTo("=1+1,-5,@x,fine,new\n");
        put("E1", "newer");
        assertThat(desk.save()).as("not asked again").isTrue();
        put("F1", "'+z");
        answers.choices.add(1);
        assertThat(desk.save()).isTrue();
        assertThat(Files.readString(file)).isEqualTo("'=1+1,-5,'@x,fine,newer,'+z\n");
        assertThat(shown("A1")).isEqualTo("=1+1");
        put("G1", "'-q");
        answers.choices.add(2);
        assertThat(desk.save()).isFalse();
    }

    @Test
    void aCharacterThatTheEncodingHasntGot() throws Exception {
        desk.open(csv("a,b\n"));
        desk.close(desk.shown());
        answers.csv = guess -> guess.with(Charset.forName("windows-1252"));
        desk.open(folder.resolve("in.csv"));
        put("A1", "\u65e5");
        answers.choices.add(1);
        assertThat(desk.save()).isFalse();
        answers.choices.add(0);
        assertThat(desk.save()).isTrue();
        assertThat(Files.readString(folder.resolve("in.csv"))).isEqualTo("\u65e5,b\n");
    }

    @Test
    void whatWasMeantIsAskedOnce() {
        answers.choices.add(0);
        put("A1", "3/4/2026");
        assertThat(shown("A1")).isEqualTo("03/04/2026");
        put("A2", "5/6/2026");
        answers.choices.add(1);
        put("A3", "1,234");
        assertThat(shown("A3")).isEqualTo("1,234");
        desk.startNew();
        put("A1", "3/4/2026");
        assertThat(shown("A1")).isEqualTo("03/04/2026");
        desk = new BookDesk(answers, new Recent(null));
        answers.choices.add(2);
        put("A1", "3/4/2026");
        assertThat(shown("A1")).isEqualTo("3/4/2026");
    }

    @Test
    void refusedFilesLeaveEverythingAsItWas() throws Exception {
        for (String each : List.of("x.pdf", "x.xlsx", "x.ods")) {
            answers.said.clear();
            desk.open(Files.writeString(folder.resolve(each), each.endsWith("pdf") ? "%PDF-1.7" : "PK"));
            assertThat(answers.said).as(each).hasSize(1);
            assertThat(desk.shown().file()).isNull();
        }
        desk.open(folder.resolve("gone.ods"));
        assertThat(answers.said).last().asString().contains("isn't there");
    }

    @Test
    void sortingAndPdf() throws Exception {
        put("A1", "name");
        put("A2", "pear");
        put("A3", "apple");
        desk.shown().editor().goTo("A1");
        answers.sortings.add(new BookDesk.Sorting(List.of(new Workbook.Order(0, false)), true));
        desk.sort();
        assertThat(answers.said).contains("sort A1:A3 [name]");
        assertThat(shown("A2")).isEqualTo("apple");
        answers.files.add(folder.resolve("a.pdf"));
        desk.savePdf();
        assertThat(Files.size(folder.resolve("a.pdf"))).isGreaterThan(1000);
        desk.shown().editor().addSheet();
        put("A1", "x");
        answers.choices.add(1);
        assertThat(desk.pages().pages()).isEqualTo(2);
        answers.choices.add(1);
        desk.deleteSheet();
        assertThat(desk.shown().editor().book().book().sheets()).hasSize(2);
    }

    /** Opens a CSV file and makes a formula in it, which CSV can't keep. */
    private Path csvWithAFormula() throws Exception {
        Path file = csv("1,2\n");
        desk.open(file);
        put("C1", "=A1+B1");
        answers.said.clear();
        return file;
    }

    @Test
    void cancellingSaveAsLeavesACsvFileAndItsKind() throws Exception {
        Path file = csvWithAFormula();
        answers.choices.add(0);   // save it as a spreadsheet, and then no file is chosen
        assertThat(desk.save()).isFalse();
        assertThat(answers.said).contains("save as in.ods");
        assertThat(Files.readString(file)).isEqualTo("1,2\n");
        assertThat(desk.shown().kind()).startsWith("CSV");
        assertThat(desk.shown().file()).isEqualTo(file);
        assertThat(desk.shown().unsaved()).isTrue();

        answers.choices.add(1);   // it asks again, and this time CSV will do
        assertThat(desk.save()).isTrue();
        assertThat(Files.readString(file)).isEqualTo("1,2,3\n");
    }

    @Test
    void aFailedSaveAsLeavesACsvFileAndItsKind() throws Exception {
        Path file = csvWithAFormula();
        answers.choices.add(0);
        answers.files.add(folder.resolve("missing/out.ods"));
        assertThat(desk.save()).isFalse();
        assertThat(answers.said).anyMatch(each -> each.startsWith("Can't Save out.ods"));
        assertThat(Files.readString(file)).isEqualTo("1,2\n");
        assertThat(desk.shown().kind()).startsWith("CSV");
        assertThat(desk.shown().file()).isEqualTo(file);

        answers.choices.add(2);
        assertThat(desk.save()).isFalse();
        assertThat(Files.readString(file)).isEqualTo("1,2\n");
    }

    @Test
    void whatWasAgreedForAFileThatWasntSavedIsntAgreedForAnother() throws Exception {
        Path file = csvWithAFormula();
        put("A2", "'=go");
        answers.choices.addAll(List.of(1, 1));   // only values, and a ' before each
        answers.files.add(folder.resolve("missing/out.csv"));
        assertThat(desk.saveAs()).isFalse();
        answers.said.clear();
        answers.choices.addAll(List.of(1, 0));   // both are asked again, and this time it's left as it is
        assertThat(desk.save()).isTrue();
        assertThat(answers.said).anyMatch(each -> each.startsWith("Save as CSV?")).anyMatch(each -> each.startsWith("Some Text Looks Like"));
        assertThat(Files.readString(file)).contains("=go").doesNotContain("'=go");
        put("C1", "=A1+B1+1");
        assertThat(desk.save()).as("asked once for the same file").isTrue();
    }

    @Test
    void aFailedSaveLeavesTheFileThatWasThere() throws Exception {
        Path folderNamedLikeAFile = Files.createDirectory(folder.resolve("full.ods"));
        put("A1", "1");
        answers.files.add(folderNamedLikeAFile);
        assertThat(desk.save()).isFalse();
        assertThat(desk.shown().file()).isNull();
        assertThat(desk.shown().unsaved()).isTrue();
        assertThat(folderNamedLikeAFile).isEmptyDirectory();
    }
}
