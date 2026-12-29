package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.Bounds;
import com.dframework.dvisualiser.Graph;
import com.dframework.dvisualiser.Help;
import com.dframework.dvisualiser.Palette;
import com.dframework.dvisualiser.Range;
import com.dframework.dvisualiser.Sheet;
import com.dframework.dvisualiser.SheetDesk;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.util.SwingIcons;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.AbstractSpinnerModel;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** The equations, their letters and the range on the left, and their graph on the right. It's drawn again as you type. */
final class EquationsView extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String HINT = "such as y = 2x + 1";

    /** One equation's row. */
    final class Row {
        final transient Sheet.Line line;
        final JTextField text;
        final JCheckBox show = new JCheckBox();
        final JButton remove;
        final JTextArea problem = problem();
        final JPanel panel = new JPanel(new BorderLayout(4, 2));

        Row(Sheet.Line line) {
            this.line = line;
            text = field(line.text(), "Equation", typed -> {
                line.setText(typed);
                refresh();
            });
            text.addActionListener(e -> addEquation());
            show.setSelected(line.isShown());
            show.setToolTipText("Show it on the graph");
            show.getAccessibleContext().setAccessibleName("Show it on the graph");
            show.addActionListener(e -> {
                line.setShown(show.isSelected());
                refresh();
            });
            remove = button("delete", "\u00d7", "Remove this equation", () -> {
                sheet.remove(line);
                rows.remove(this);
                layOutRows();
                refresh();
            });
            JPanel before = new JPanel(new BorderLayout(4, 0));
            before.add(show, BorderLayout.WEST);
            before.add(new JLabel(new Swatch(line.colour())), BorderLayout.CENTER);
            JPanel top = new JPanel(new BorderLayout(6, 0));
            top.add(before, BorderLayout.WEST);
            top.add(text, BorderLayout.CENTER);
            top.add(remove, BorderLayout.EAST);
            panel.add(top, BorderLayout.CENTER);
            panel.add(problem, BorderLayout.SOUTH);
            panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
            panel.setAlignmentX(LEFT_ALIGNMENT);
        }
    }

    /** One letter's box. */
    final class LetterRow {
        final JTextField value;
        final JTextArea problem = problem();
        final JLabel label;

        LetterRow(String letter) {
            label = new JLabel(letter + " =");
            value = field(sheet.letterText(letter), "Value of " + letter, typed -> {
                sheet.setLetter(letter, typed);
                refresh();
            });
            label.setLabelFor(value);
        }
    }

    /** An axis's range: a spinner for each end, and what's wrong with them. */
    final class RangeRow {
        final JSpinner from;
        final JSpinner to;
        final JTextArea problem = problem();
        private final transient Bounds bounds;
        private final transient Supplier<Range> shown;
        private final JPanel panel = new JPanel(new GridBagLayout());
        private boolean setting;

        /** @param shown this axis's range on the graph now */
        RangeRow(Bounds bounds, String axis, Supplier<Range> shown) {
            this.bounds = bounds;
            this.shown = shown;
            from = spinner("Lowest " + axis, true);
            to = spinner("Highest " + axis, false);
            place(panel, new JLabel("From"), 0, 0, 0);
            place(panel, from, 1, 0, 1);
            place(panel, new JLabel("to"), 2, 0, 0);
            place(panel, to, 3, 0, 1);
        }

        private JSpinner spinner(String name, boolean low) {
            JSpinner spinner = new JSpinner(new AbstractSpinnerModel() {
                private static final long serialVersionUID = 1L;

                @Override
                public Object getValue() {
                    return low ? bounds.from() : bounds.to();
                }

                @Override
                public void setValue(Object pressed) {
                    if (pressed instanceof Boolean up) {
                        press(low, up);
                    }
                }

                // An arrow asks for the value to go to and sets it: these say which way, and press() works it out.
                @Override
                public Object getNextValue() {
                    return true;
                }

                @Override
                public Object getPreviousValue() {
                    return false;
                }
            });
            spinner.setEditor(new Typing(spinner, name, () -> typed()));
            spinner.getAccessibleContext().setAccessibleName(name);
            return spinner;
        }

        private void press(boolean low, boolean up) {
            bounds.press(low, up, shown.get());
            reload();
            refresh();
        }

        /** Shows the range the sheet has. */
        void reload() {
            setting = true;
            box(from).setText(bounds.from());
            box(to).setText(bounds.to());
            setting = false;
        }

        private void typed() {
            if (!setting) {
                bounds.set(box(from).getText(), box(to).getText());
                refresh();
            }
        }
    }

    /** A spinner's box, for typing anything that comes to a number, or nothing. The sheet reads it, not the box. */
    private static final class Typing extends JSpinner.DefaultEditor {
        private static final long serialVersionUID = 1L;

        Typing(JSpinner spinner, String name, Runnable typed) {
            super(spinner);
            JFormattedTextField box = getTextField();
            box.setFormatterFactory(null);
            box.setFocusLostBehavior(JFormattedTextField.PERSIST);
            box.setEditable(true);
            box.setColumns(4);
            box.setHorizontalAlignment(SwingConstants.LEADING);
            box.putClientProperty("JTextField.placeholderText", "auto");
            box.getAccessibleContext().setAccessibleName(name);
            onTyping(box, text -> typed.run());
        }
    }

    /** The box to type in, in a spinner. */
    static JTextField box(JSpinner spinner) {
        return ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
    }

    /** A block of an equation's colour, in the shade that suits the theme. */
    private record Swatch(int colour) implements Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(new Color(Palette.rgb(colour, isDark(c.getBackground()))));
            g.fillRect(x, y, getIconWidth(), getIconHeight());
        }

        @Override
        public int getIconWidth() {
            return 12;
        }

        @Override
        public int getIconHeight() {
            return 12;
        }
    }

    /** The left side: as wide as there's room for, and scrolled only up and down. */
    static final class Column extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        /** Puts these one under another. */
        Column(JComponent... parts) {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            for (JComponent part : parts) {
                part.setAlignmentX(LEFT_ALIGNMENT);
                add(part);
                add(Box.createVerticalStrut(6));
            }
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private final transient SheetDesk desk;
    private final transient Sheet sheet;
    private transient Consumer<String> titled = title -> { };
    final transient List<Row> rows = new ArrayList<>();
    final transient Map<String, LetterRow> letters = new LinkedHashMap<>();
    final transient RangeRow x;
    final transient RangeRow y;
    final JButton add;
    private final JPanel rowsPanel = new JPanel();
    private final JPanel lettersPanel = new JPanel(new GridBagLayout());
    private final JLabel lettersHeading = heading("Values");
    private final GraphPanel picture = new GraphPanel();
    transient Graph graph;

    EquationsView(SheetDesk desk) {
        super(new BorderLayout());
        this.desk = desk;
        this.sheet = desk.sheet();
        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        add = button("add", "+", "Add an equation (Enter, in an equation)", this::addEquation);

        JPanel head = new JPanel(new BorderLayout());
        head.add(heading("Equations"), BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        buttons.add(add);
        buttons.add(HelpWindow.button(Help.DECK));
        head.add(buttons, BorderLayout.EAST);

        x = new RangeRow(sheet.x(), "x", () -> graph.x());
        y = new RangeRow(sheet.y(), "y", () -> graph.y());
        JTextArea hint = words("Leave both ends empty for a range that shows the curves.");

        Column column = new Column(head, rowsPanel, lettersHeading, lettersPanel, heading("Range of x"), x.panel, x.problem,
                heading("Range of y"), y.panel, y.problem, hint);
        add(besideGraph(column, picture), BorderLayout.CENTER);

        sheet.lines().forEach(line -> rows.add(new Row(line)));
        layOutRows();
        layOutLetters();
        refresh();
    }

    /** Adds an empty equation, ready to type in. */
    void addEquation() {
        Row row = new Row(sheet.add(""));
        row.text.putClientProperty("JTextField.placeholderText", HINT);
        rows.add(row);
        layOutRows();
        refresh();
        row.text.requestFocusInWindow();
        SwingUtilities.invokeLater(() -> rowsPanel.scrollRectToVisible(row.panel.getBounds()));
    }

    /** Tells this the window's title, now and each time it changes. */
    void onTitle(Consumer<String> show) {
        titled = show;
        titled.accept(desk.title());
    }

    void startNew() {
        if (desk.startNew()) {
            reload();
            rows.get(0).text.putClientProperty("JTextField.placeholderText", HINT);
            rows.get(0).text.requestFocusInWindow();
        }
    }

    void open() {
        if (desk.open()) {
            reload();
        }
    }

    void save() {
        desk.save();
        titled.accept(desk.title());
    }

    void saveAs() {
        desk.saveAs();
        titled.accept(desk.title());
    }

    /** Whether what's here can go: it's saved, or it doesn't need to be. */
    boolean mayLeave() {
        boolean may = desk.mayLeave();
        titled.accept(desk.title());
        return may;
    }

    /** Shows what's on the sheet now, once another has been opened. */
    private void reload() {
        rows.clear();
        sheet.lines().forEach(line -> rows.add(new Row(line)));
        layOutRows();
        letters.clear();
        layOutLetters();
        x.reload();
        y.reload();
        refresh();
    }

    /** Puts the cursor in this range. */
    void choose(RangeRow range) {
        box(range.from).requestFocusInWindow();
    }

    private void layOutRows() {
        rowsPanel.removeAll();
        rows.forEach(row -> rowsPanel.add(row.panel));
        rowsPanel.revalidate();
        rowsPanel.repaint();
    }

    /** Works the graph out again, and shows what's wrong beside each thing that is. */
    private void refresh() {
        graph = sheet.graph();
        rows.forEach(row -> say(row.problem, row.line.problem()));
        if (!List.copyOf(letters.keySet()).equals(List.copyOf(sheet.letters()))) {
            layOutLetters();
        }
        letters.forEach((letter, row) -> say(row.problem, sheet.letterProblem(letter)));
        say(x.problem, sheet.x().problem());
        say(y.problem, sheet.y().problem());
        picture.show(graph);
        titled.accept(desk.title());
    }

    private void layOutLetters() {
        Map<String, LetterRow> before = Map.copyOf(letters);
        letters.clear();
        lettersPanel.removeAll();
        int y = 0;
        for (String letter : sheet.letters()) {
            LetterRow row = before.containsKey(letter) ? before.get(letter) : new LetterRow(letter);
            letters.put(letter, row);
            place(lettersPanel, row.label, 0, y, 0);
            place(lettersPanel, row.value, 1, y, 1);
            place(lettersPanel, row.problem, 1, y + 1, 1);
            y += 2;
        }
        lettersHeading.setVisible(!letters.isEmpty());
        lettersPanel.setVisible(!letters.isEmpty());
        lettersPanel.revalidate();
        lettersPanel.repaint();
    }

    /** The controls on the left, scrolled if they don't fit, and the graph on the right. */
    static JSplitPane besideGraph(Column column, GraphPanel picture) {
        JScrollPane left = new JScrollPane(column, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        left.setBorder(null);
        left.setMinimumSize(new Dimension(200, 100));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, picture);
        split.setDividerLocation(300);
        split.setResizeWeight(0);
        split.setContinuousLayout(true);
        split.setBorder(null);
        return split;
    }

    private static void place(JPanel panel, JComponent part, int x, int y, double weight) {
        panel.add(part, new GridBagConstraints(x, y, 1, 1, weight, 0, GridBagConstraints.LINE_START,
                GridBagConstraints.HORIZONTAL, new Insets(2, 0, 2, 6), 0, 0));
    }

    private static void say(JTextArea where, String what) {
        where.setText(what);
        where.setVisible(!what.isEmpty());
    }

    static JLabel heading(String text) {
        JLabel heading = new JLabel(text);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        return heading;
    }

    /** Words that wrap to the width there is. */
    static JTextArea words(String text) {
        JTextArea words = problem();
        words.setText(text);
        words.setVisible(true);
        words.setForeground(null);
        return words;
    }

    /** Words that wrap to the width there is, in red. */
    private static JTextArea problem() {
        JTextArea words = new JTextArea() {
            private static final long serialVersionUID = 1L;

            @Override
            public void updateUI() {
                super.updateUI();
                setFont(UIManager.getFont("Label.font"));
                setBorder(null);
            }
        };
        words.setEditable(false);
        words.setFocusable(false);
        words.setOpaque(false);
        words.setLineWrap(true);
        words.setWrapStyleWord(true);
        words.setForeground(new Color(0xE0443E));
        words.setVisible(false);
        return words;
    }

    private static JTextField field(String text, String name, Consumer<String> typed) {
        JTextField field = new JTextField(text);
        field.getAccessibleContext().setAccessibleName(name);
        onTyping(field, typed);
        return field;
    }

    private static void onTyping(JTextField field, Consumer<String> typed) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                typed.accept(field.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                typed.accept(field.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // Plain text has no styles to change.
            }
        });
    }

    /** @param text what it says when the icon set, Classic, has no such icon */
    private static JButton button(String icon, String text, String tip, Runnable action) {
        JButton button = new JButton();
        button.setToolTipText(tip);
        button.getAccessibleContext().setAccessibleName(tip);
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.setMargin(new Insets(3, 3, 3, 3));
        Runnable set = () -> {
            button.setIcon(SwingIcons.small(icon, 16).orElse(null));
            button.setText(button.getIcon() == null ? text : null);
        };
        set.run();
        SwingIcons.onChange(set);
        button.addActionListener(e -> action.run());
        return button;
    }

    private static boolean isDark(Color colour) {
        return colour.getRed() + colour.getGreen() + colour.getBlue() < 384;
    }
}
