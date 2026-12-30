package com.dframework.office.swing;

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
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

/** Asks a person what DNumeri has to know, with Swing's own dialogs. */
final class NumeriAsks implements BookDesk.Asks {

    private final SwingAsks asks;

    NumeriAsks(SwingAsks asks) {
        this.asks = asks;
    }

    @Override
    public Path open() {
        return asks.open("Open a Workbook", new FileNameExtensionFilter("Spreadsheets (OpenDocument and CSV)", "ods", "csv", "tsv", "txt"));
    }

    @Override
    public Path saveAs(String name, Kind kind, Path folder) {
        Map<FileFilter, Kind> kinds = new LinkedHashMap<>();
        kinds.put(new FileNameExtensionFilter("OpenDocument spreadsheet (*.ods)", "ods"), Kind.ODS);
        kinds.put(new FileNameExtensionFilter("CSV, one sheet's values (*.csv)", "csv"), Kind.CSV);
        JFileChooser chooser = asks.saver("Save As", name, folder);
        kinds.forEach((filter, each) -> {
            chooser.addChoosableFileFilter(filter);
            if (each == kind) {
                chooser.setFileFilter(filter);
            }
        });
        // Choosing another kind changes the name to match.
        chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
            String now = chooser.getUI() instanceof javax.swing.plaf.basic.BasicFileChooserUI ui ? ui.getFileName() : null;
            if (now != null && !now.isBlank() && kinds.get(chooser.getFileFilter()) != null) {
                String only = new java.io.File(now).getName().replaceFirst("(?i)\\.(ods|csv)$", "");
                chooser.setSelectedFile(new java.io.File(chooser.getCurrentDirectory(), only + kinds.get(chooser.getFileFilter()).ending()));
            }
        });
        return asks.saved(chooser, chosen -> BookFile.named(chosen, kinds.getOrDefault(chooser.getFileFilter(), kind)));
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

    private boolean ask(String title, JPanel form, String yes) {
        Object[] choices = {yes, "Cancel"};
        return JOptionPane.showOptionDialog(asks.owner(), form, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, choices, choices[0]) == 0;
    }

    @Override
    public String sheetName(String now) {
        return (String) JOptionPane.showInputDialog(asks.owner(), "The sheet's name", "Rename Sheet", JOptionPane.PLAIN_MESSAGE, null, null, now);
    }

    @Override
    public BookPages.Setup pageSetup(BookPages.Setup now) {
        PageForm form = new PageForm(now);
        return ask("Page Setup", form.panel, "OK") ? form.setup() : null;
    }

    /** The paper, and how the sheet fits on it. */
    static final class PageForm {
        final JPanel panel = new JPanel(new BorderLayout(0, 8));
        final SwingAsks.PageForm page;
        final JCheckBox fit = new JCheckBox("Make it small enough for every column to fit on a page");
        final JCheckBox lines = new JCheckBox("Print the lines between the cells");

        PageForm(BookPages.Setup now) {
            page = new SwingAsks.PageForm(now.page());
            fit.setSelected(now.fit());
            lines.setSelected(now.lines());
            JPanel boxes = new JPanel(new BorderLayout());
            boxes.add(fit, BorderLayout.NORTH);
            boxes.add(lines, BorderLayout.SOUTH);
            panel.add(page.panel, BorderLayout.CENTER);
            panel.add(boxes, BorderLayout.SOUTH);
        }

        BookPages.Setup setup() {
            return new BookPages.Setup(page.page(), fit.isSelected(), lines.isSelected());
        }
    }

    @Override
    public BookDesk.Sorting sort(Area area, List<String> headings) {
        SortForm form = new SortForm(area, headings);
        return ask("Sort " + area.name(), form.panel, "Sort") ? form.sorting() : null;
    }

    /** Up to three columns to sort by. */
    static final class SortForm {
        final JPanel panel;
        final List<JComboBox<String>> columns = new ArrayList<>();
        final List<JComboBox<String>> ways = new ArrayList<>();
        final JCheckBox heading = new JCheckBox("The first row is a heading, and stays at the top");
        private final Area area;

        SortForm(Area area, List<String> headings) {
            this.area = area;
            List<Object> rows = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                JComboBox<String> column = new JComboBox<>();
                if (i > 0) {
                    column.addItem("(nothing more)");
                }
                for (int c = 0; c < Math.min(headings.size(), 500); c++) {
                    String words = headings.get(c);
                    column.addItem("Column " + Area.column(area.left() + c) + (words.isBlank() ? "" : ", " + (words.length() > 30 ? words.substring(0, 30) + "\u2026" : words)));
                }
                JComboBox<String> way = new JComboBox<>(new String[] {"Smallest first, or A to Z", "Largest first, or Z to A"});
                columns.add(column);
                ways.add(way);
                rows.addAll(List.of(i == 0 ? "Sort by" : "and then by", column, "", way));
            }
            JPanel form = SwingAsks.form(rows.toArray());
            panel = new JPanel(new BorderLayout(0, 8));
            panel.add(form, BorderLayout.CENTER);
            panel.add(heading, BorderLayout.SOUTH);
        }

        BookDesk.Sorting sorting() {
            List<Workbook.Order> by = new ArrayList<>();
            for (int i = 0; i < columns.size(); i++) {
                int chosen = columns.get(i).getSelectedIndex() - (i == 0 ? 0 : 1);
                if (chosen >= 0) {
                    by.add(new Workbook.Order(area.left() + chosen, ways.get(i).getSelectedIndex() == 1));
                }
            }
            return new BookDesk.Sorting(by, heading.isSelected());
        }
    }

    @Override
    public Csv.Form csv(String name, byte[] file, Csv.Form guess) {
        CsvForm form = new CsvForm(file, guess);
        return ask("Open " + name, form.panel, "Open") ? form.form() : null;
    }

    /** How to read a CSV file, with its first rows. */
    static final class CsvForm {
        private static final int ROWS = 12;
        private static final int COLUMNS = 60;
        final JPanel panel = new JPanel(new BorderLayout(0, 8));
        final JComboBox<String> separator = new JComboBox<>();
        final JComboBox<String> encoding = new JComboBox<>();
        final JComboBox<String> values = new JComboBox<>(new String[] {"Numbers and dates, where that's plain", "Text, just as it is in the file"});
        final JComboBox<String> decimal = new JComboBox<>(new String[] {"A point, as in 1.5", "A comma, as in 1,5"});
        final JComboBox<String> dates = new JComboBox<>(new String[] {"Leave them as text", "The day is first", "The month is first"});
        final JLabel said = new JLabel(" ");
        final DefaultTableModel preview = new DefaultTableModel();
        private final byte[] file;
        private final Csv.Form guess;

        CsvForm(byte[] file, Csv.Form guess) {
            this.file = file;
            this.guess = guess;
            for (Csv.Separator each : Csv.Separator.values()) {
                separator.addItem(switch (each) {
                    case COMMA -> "Comma ,";
                    case SEMICOLON -> "Semicolon ;";
                    case TAB -> "Tab";
                    case BAR -> "Bar |";
                });
            }
            Csv.ENCODINGS.forEach(each -> encoding.addItem(each.displayName()));
            separator.setSelectedIndex(guess.separator().ordinal());
            encoding.setSelectedIndex(Math.max(0, Csv.ENCODINGS.indexOf(guess.encoding())));
            JTable table = new JTable(preview);
            table.setEnabled(false);
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            table.setPreferredScrollableViewportSize(new Dimension(520, table.getRowHeight() * 8));
            JPanel below = new JPanel(new BorderLayout(0, 4));
            below.add(new JScrollPane(table), BorderLayout.CENTER);
            below.add(said, BorderLayout.SOUTH);
            panel.add(SwingAsks.form("Between the values", separator, "Text encoding", encoding, "Read values as", values, "In a decimal", decimal, "Dates such as 3/4/2026", dates),
                    BorderLayout.NORTH);
            panel.add(below, BorderLayout.CENTER);
            for (JComboBox<String> each : List.of(separator, encoding, values)) {
                each.addActionListener(e -> show());
            }
            show();
        }

        private void show() {
            decimal.setEnabled(values.getSelectedIndex() == 0);
            dates.setEnabled(values.getSelectedIndex() == 0);
            try {
                Csv.Preview now = Csv.preview(file, form(), ROWS);
                int wide = Math.min(COLUMNS, now.rows().stream().mapToInt(List::size).max().orElse(1));
                preview.setDataVector(now.rows().stream().map(List::toArray).toArray(Object[][]::new), IntStream.range(0, wide).mapToObj(Area::column).toArray());
                say(now.damaged() ? "Some characters can't be read this way. Try another encoding." : " ");
            } catch (SheetException e) {
                preview.setDataVector(new Object[0][], new Object[] {"A"});
                say(e.getMessage());
            }
        }

        private void say(String words) {
            said.setText(words);
            said.setForeground(new Color(0xC2410C));
        }

        Csv.Form form() {
            Entry.Order order = switch (dates.getSelectedIndex()) {
                case 1 -> Entry.Order.DAY_FIRST;
                case 2 -> Entry.Order.MONTH_FIRST;
                default -> null;
            };
            return guess.with(Csv.Separator.values()[separator.getSelectedIndex()]).with(Csv.ENCODINGS.get(encoding.getSelectedIndex()))
                    .withNumbers(values.getSelectedIndex() == 0).with(decimal.getSelectedIndex() == 1 ? Marks.COMMA : Marks.POINT).with(order);
        }
    }
}
