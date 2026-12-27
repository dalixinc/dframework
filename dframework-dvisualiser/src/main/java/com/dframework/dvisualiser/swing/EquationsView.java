package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.Graph;
import com.dframework.dvisualiser.Palette;
import com.dframework.dvisualiser.Sheet;
import com.dframework.swing.util.SwingIcons;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** The equations, their letters and the range on the left, and their graph on the right. It's drawn again as you type. */
final class EquationsView extends JPanel {

    private static final long serialVersionUID = 1L;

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
            show.setSelected(true);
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
    private static final class Column extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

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

    /** The graph, at whatever size it's given. */
    private final class Picture extends JPanel {
        private static final long serialVersionUID = 1L;

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                Color paper = or(UIManager.getColor("TextArea.background"), Color.WHITE);
                g.setColor(paper);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                graph.draw(new SwingGraphPen(g, or(UIManager.getFont("Label.font"), g.getFont()),
                        or(UIManager.getColor("TextArea.foreground"), Color.BLACK), paper), getWidth(), getHeight());
            } finally {
                g.dispose();
            }
        }
    }

    private final transient Sheet sheet;
    final transient List<Row> rows = new ArrayList<>();
    final transient Map<String, LetterRow> letters = new LinkedHashMap<>();
    final JTextField from;
    final JTextField to;
    final JTextArea rangeProblem = problem();
    final JButton add;
    private final JPanel rowsPanel = new JPanel();
    private final JPanel lettersPanel = new JPanel(new GridBagLayout());
    private final JLabel lettersHeading = heading("Values");
    private final Picture picture = new Picture();
    transient Graph graph;

    EquationsView(Sheet sheet) {
        super(new BorderLayout());
        this.sheet = sheet;
        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));
        add = button("add", "+", "Add an equation (Enter, in an equation)", this::addEquation);

        JPanel head = new JPanel(new BorderLayout());
        head.add(heading("Equations"), BorderLayout.CENTER);
        head.add(add, BorderLayout.EAST);

        from = field("", "Lowest x", typed -> setRange());
        to = field("", "Highest x", typed -> setRange());
        from.setColumns(5);
        to.setColumns(5);
        from.putClientProperty("JTextField.placeholderText", "auto");
        to.putClientProperty("JTextField.placeholderText", "auto");
        JPanel range = new JPanel(new GridBagLayout());
        place(range, new JLabel("From"), 0, 0, 0);
        place(range, from, 1, 0, 1);
        place(range, new JLabel("to"), 2, 0, 0);
        place(range, to, 3, 0, 1);
        JTextArea hint = problem();
        hint.setText("Leave both empty for a range that shows the curves.");
        hint.setVisible(true);
        hint.setForeground(null);

        Column column = new Column();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        for (JComponent part : new JComponent[] {head, rowsPanel, lettersHeading, lettersPanel, heading("Range of x"), range,
                rangeProblem, hint}) {
            part.setAlignmentX(LEFT_ALIGNMENT);
            column.add(part);
            column.add(Box.createVerticalStrut(6));
        }
        JScrollPane left = new JScrollPane(column, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        left.setBorder(null);
        left.setMinimumSize(new Dimension(200, 100));
        picture.setMinimumSize(new Dimension(200, 100));
        picture.getAccessibleContext().setAccessibleName("Graph");
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, picture);
        split.setDividerLocation(280);
        split.setResizeWeight(0);
        split.setContinuousLayout(true);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        sheet.lines().forEach(line -> rows.add(new Row(line)));
        layOutRows();
        layOutLetters();
        refresh();
    }

    /** Adds an empty equation, ready to type in. */
    void addEquation() {
        Row row = new Row(sheet.add(""));
        row.text.putClientProperty("JTextField.placeholderText", "such as y = 2x + 1");
        rows.add(row);
        layOutRows();
        refresh();
        row.text.requestFocusInWindow();
        SwingUtilities.invokeLater(() -> rowsPanel.scrollRectToVisible(row.panel.getBounds()));
    }

    /** Puts the cursor in the range. */
    void chooseRange() {
        from.requestFocusInWindow();
    }

    private void setRange() {
        sheet.setRange(from.getText(), to.getText());
        refresh();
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
        say(rangeProblem, sheet.rangeProblem());
        picture.repaint();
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

    private static void place(JPanel panel, JComponent part, int x, int y, double weight) {
        panel.add(part, new GridBagConstraints(x, y, 1, 1, weight, 0, GridBagConstraints.LINE_START,
                GridBagConstraints.HORIZONTAL, new Insets(2, 0, 2, 6), 0, 0));
    }

    private static void say(JTextArea where, String what) {
        where.setText(what);
        where.setVisible(!what.isEmpty());
    }

    private static JLabel heading(String text) {
        JLabel heading = new JLabel(text);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        return heading;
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
        return field;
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

    private static <T> T or(T value, T otherwise) {
        return value != null ? value : otherwise;
    }
}
