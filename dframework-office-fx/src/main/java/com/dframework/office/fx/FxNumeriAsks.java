package com.dframework.office.fx;

import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookFile;
import com.dframework.office.numeri.BookFile.Kind;
import com.dframework.office.numeri.BookPages;
import com.dframework.office.numeri.Csv;
import com.dframework.office.numeri.Entry;
import com.dframework.office.numeri.Marks;
import com.dframework.office.numeri.SheetException;
import com.dframework.office.numeri.Workbook;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;

/** Asks a person what DNumeri has to know, with JavaFX's own dialogs. */
final class FxNumeriAsks implements BookDesk.Asks {

    private final FxAsks asks;

    FxNumeriAsks(FxAsks asks) {
        this.asks = asks;
    }

    @Override
    public Path open() {
        return asks.open(asks.chooser("Open a Workbook", null, FxAsks.filter("Spreadsheets (OpenDocument and CSV)", "ods", "csv", "tsv", "txt"),
                new ExtensionFilter("All files", "*.*")));
    }

    @Override
    public Path saveAs(String name, Kind kind, Path folder) {
        Map<ExtensionFilter, Kind> kinds = new LinkedHashMap<>();
        kinds.put(new ExtensionFilter("OpenDocument spreadsheet (*.ods)", "*.ods"), Kind.ODS);
        kinds.put(new ExtensionFilter("CSV, one sheet's values (*.csv)", "*.csv"), Kind.CSV);
        FileChooser chooser = asks.chooser("Save As", folder, kinds.keySet().toArray(ExtensionFilter[]::new));
        kinds.forEach((filter, each) -> {
            if (each == kind) {
                chooser.setSelectedExtensionFilter(filter);
            }
        });
        // Without an ending, so that choosing another kind is what decides it.
        chooser.setInitialFileName(name.replaceFirst("(?i)\\.(ods|csv)$", ""));
        return asks.saved(chooser, chosen -> BookFile.named(chosen, kinds.getOrDefault(chooser.getSelectedExtensionFilter(), kind)));
    }

    @Override
    public Path saveAsPdf(String name, Path folder) {
        return asks.saveAsPdf(name, folder);
    }

    @Override
    public int choose(String title, String words, String... choices) {
        return asks.choose(title, words, choices);
    }

    @Override
    public void problem(String title, String words) {
        asks.problem(title, words);
    }

    @Override
    public void note(String words) {
        asks.note(words);
    }

    private boolean ask(String title, Node form, String yes) {
        ButtonType go = new ButtonType(yes, ButtonData.OK_DONE);
        return asks.ask(FxAsks.dialog(title, form, go, ButtonType.CANCEL)) == go;
    }

    @Override
    public String sheetName(String now) {
        TextInputDialog dialog = new TextInputDialog(now);
        dialog.initOwner(asks.window());
        dialog.setTitle("Rename Sheet");
        dialog.setHeaderText(null);
        dialog.setGraphic(null);
        dialog.setContentText("The sheet's name");
        return dialog.showAndWait().orElse(null);
    }

    @Override
    public BookPages.Setup pageSetup(BookPages.Setup now) {
        PageForm form = new PageForm(now);
        return ask("Page Setup", form.pane, "OK") ? form.setup() : null;
    }

    /** The paper, and how the sheet fits on it. */
    static final class PageForm {
        final VBox pane;
        final FxAsks.PageForm page;
        final CheckBox fit = new CheckBox("Make it small enough for every column to fit on a page");
        final CheckBox lines = new CheckBox("Print the lines between the cells");

        PageForm(BookPages.Setup now) {
            page = new FxAsks.PageForm(now.page());
            fit.setSelected(now.fit());
            lines.setSelected(now.lines());
            pane = new VBox(8, page.pane, fit, lines);
        }

        BookPages.Setup setup() {
            return new BookPages.Setup(page.page(), fit.isSelected(), lines.isSelected());
        }
    }

    private static ComboBox<String> combo(List<String> choices) {
        ComboBox<String> box = new ComboBox<>();
        box.getItems().setAll(choices);
        box.getSelectionModel().select(0);
        return box;
    }

    private static int chosen(ComboBox<String> box) {
        return box.getSelectionModel().getSelectedIndex();
    }

    @Override
    public BookDesk.Sorting sort(Area area, List<String> headings) {
        SortForm form = new SortForm(area, headings);
        return ask("Sort " + area.name(), form.pane, "Sort") ? form.sorting() : null;
    }

    /** Up to three columns to sort by. */
    static final class SortForm {
        final VBox pane;
        final List<ComboBox<String>> columns = new ArrayList<>();
        final List<ComboBox<String>> ways = new ArrayList<>();
        final CheckBox heading = new CheckBox("The first row is a heading, and stays at the top");
        private final Area area;

        SortForm(Area area, List<String> headings) {
            this.area = area;
            List<String> names = new ArrayList<>();
            for (int c = 0; c < Math.min(headings.size(), 500); c++) {
                String words = headings.get(c);
                names.add("Column " + Area.column(area.left() + c) + (words.isBlank() ? "" : ", " + (words.length() > 30 ? words.substring(0, 30) + "\u2026" : words)));
            }
            List<Object> rows = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                ComboBox<String> column = combo(names);
                if (i > 0) {
                    column.getItems().addFirst("(nothing more)");
                    column.getSelectionModel().select(0);
                }
                ComboBox<String> way = combo(List.of("Smallest first, or A to Z", "Largest first, or Z to A"));
                columns.add(column);
                ways.add(way);
                rows.addAll(List.of(i == 0 ? "Sort by" : "and then by", column, "", way));
            }
            pane = new VBox(8, FxAsks.form(rows.toArray()), heading);
        }

        BookDesk.Sorting sorting() {
            List<Workbook.Order> by = new ArrayList<>();
            for (int i = 0; i < columns.size(); i++) {
                int column = chosen(columns.get(i)) - (i == 0 ? 0 : 1);
                if (column >= 0) {
                    by.add(new Workbook.Order(area.left() + column, chosen(ways.get(i)) == 1));
                }
            }
            return new BookDesk.Sorting(by, heading.isSelected());
        }
    }

    @Override
    public Csv.Form csv(String name, byte[] file, Csv.Form guess) {
        CsvForm form = new CsvForm(file, guess);
        return ask("Open " + name, form.pane, "Open") ? form.form() : null;
    }

    /** How to read a CSV file, with its first rows. */
    static final class CsvForm {
        private static final int ROWS = 12;
        private static final int COLUMNS = 60;
        final VBox pane;
        final ComboBox<String> separator = combo(List.of("Comma ,", "Semicolon ;", "Tab", "Bar |"));
        final ComboBox<String> encoding = combo(Csv.ENCODINGS.stream().map(java.nio.charset.Charset::displayName).toList());
        final ComboBox<String> values = combo(List.of("Numbers and dates, where that's plain", "Text, just as it is in the file"));
        final ComboBox<String> decimal = combo(List.of("A point, as in 1.5", "A comma, as in 1,5"));
        final ComboBox<String> dates = combo(List.of("Leave them as text", "The day is first", "The month is first"));
        final Label said = new Label(" ");
        final TableView<List<String>> preview = new TableView<>();
        private final byte[] file;
        private final Csv.Form guess;

        CsvForm(byte[] file, Csv.Form guess) {
            this.file = file;
            this.guess = guess;
            separator.getSelectionModel().select(guess.separator().ordinal());
            encoding.getSelectionModel().select(Math.max(0, Csv.ENCODINGS.indexOf(guess.encoding())));
            preview.setPrefSize(540, 230);
            preview.setSelectionModel(null);
            said.setStyle("-fx-text-fill: #C2410C;");
            pane = new VBox(8, FxAsks.form("Between the values", separator, "Text encoding", encoding, "Read values as", values, "In a decimal", decimal,
                    "Dates such as 3/4/2026", dates), preview, said);
            for (ComboBox<String> each : List.of(separator, encoding, values)) {
                each.getSelectionModel().selectedIndexProperty().addListener(e -> show());
            }
            show();
        }

        private void show() {
            decimal.setDisable(chosen(values) != 0);
            dates.setDisable(chosen(values) != 0);
            preview.getItems().clear();
            preview.getColumns().clear();
            try {
                Csv.Preview now = Csv.preview(file, form(), ROWS);
                int wide = Math.min(COLUMNS, now.rows().stream().mapToInt(List::size).max().orElse(1));
                for (int i = 0; i < wide; i++) {
                    int at = i;
                    TableColumn<List<String>, String> column = new TableColumn<>(Area.column(i));
                    column.setSortable(false);
                    column.setPrefWidth(90);
                    column.setCellValueFactory(row -> new ReadOnlyStringWrapper(at < row.getValue().size() ? row.getValue().get(at) : ""));
                    preview.getColumns().add(column);
                }
                preview.getItems().setAll(now.rows());
                said.setText(now.damaged() ? "Some characters can't be read this way. Try another encoding." : " ");
            } catch (SheetException e) {
                said.setText(e.getMessage());
            }
        }

        Csv.Form form() {
            Entry.Order order = switch (chosen(dates)) {
                case 1 -> Entry.Order.DAY_FIRST;
                case 2 -> Entry.Order.MONTH_FIRST;
                default -> null;
            };
            return guess.with(Csv.Separator.values()[chosen(separator)]).with(Csv.ENCODINGS.get(chosen(encoding))).withNumbers(chosen(values) == 0)
                    .with(chosen(decimal) == 1 ? Marks.COMMA : Marks.POINT).with(order);
        }
    }
}
