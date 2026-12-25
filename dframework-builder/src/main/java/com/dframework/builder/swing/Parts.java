package com.dframework.builder.swing;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;

import com.dframework.builder.DesignCheck;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.core.field.Validator;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;

/**
 * Makes the Swing components for one widget of a built Cartridge: the same ones in the builder's page as when it
 * runs, so what's built is what you get.
 */
final class Parts {

    /** What the table says before a connector has filled it. */
    static final String TABLE_EMPTY = "Rows from a connector appear here.";

    /**
     * One widget's components.
     *
     * @param row     everything for it, to put on the page
     * @param control what holds its value or shows what comes back: a field, list, switch, button, table or text
     */
    record Part(JComponent row, JComponent control) {
    }

    private Parts() {
    }

    /**
     * @param labelWidth how wide the labels beside fields and lists are, so they line up
     * @param hood       makes the Under the hood pane
     */
    static Part build(Widget w, int labelWidth, Supplier<JComponent> hood) {
        return switch (w.kind()) {
            case HEADING -> {
                JLabel heading = new JLabel(w.value("text"));
                heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() + 6f));
                yield new Part(padded(heading), heading);
            }
            case TEXT -> {
                JTextArea text = new JTextArea(w.value("text"));
                text.setEditable(false);
                text.setLineWrap(true);
                text.setWrapStyleWord(true);
                text.setOpaque(false);
                text.setFocusable(false);
                text.setFont(new JLabel().getFont());
                text.setBorder(BorderFactory.createEmptyBorder());
                yield new Part(padded(text), text);
            }
            case FIELD -> {
                DTextField field = new DTextField(w.value("value"), 20);
                field.putClientProperty("JTextField.placeholderText", w.value("placeholder"));
                validator(w.value("check"), w.value("label")).ifPresent(field::setValidator);
                field.getAccessibleContext().setAccessibleName(w.value("label"));
                yield new Part(labelled(w.value("label"), field, labelWidth), field);
            }
            case CHOICE -> {
                JComboBox<String> choice = new JComboBox<>(DesignCheck.options(w).toArray(String[]::new));
                choice.getAccessibleContext().setAccessibleName(w.value("label"));
                yield new Part(labelled(w.value("label"), choice, labelWidth), choice);
            }
            case SWITCH -> {
                DToggleSwitch toggle = new DToggleSwitch(w.value("label"), w.isOn("on"));
                yield new Part(labelled("", toggle, labelWidth), toggle);
            }
            case BUTTON -> {
                JButton button = new JButton(w.value("label"));
                JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                row.setOpaque(false);
                row.add(button);
                yield new Part(row, button);
            }
            case TABLE -> {
                DTable table = new DTable(new DefaultTableModel());
                table.setEmptyText(TABLE_EMPTY);
                JComponent body = w.isOn("search") ? new DTablePanel(table, "Search the rows")
                        : new JScrollPane(table);
                yield new Part(titled(w.value("label"), body), table);
            }
            case OUTPUT -> {
                JTextArea text = new JTextArea(6, 40);
                text.setEditable(false);
                text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, text.getFont().getSize()));
                text.getAccessibleContext().setAccessibleName(w.value("label").isEmpty() ? "Output"
                        : w.value("label"));
                yield new Part(titled(w.value("label"), new JScrollPane(text)), text);
            }
            case UNDER_THE_HOOD -> {
                JComponent pane = hood.get();
                yield new Part(pane, pane);
            }
        };
    }

    /** The check a field's {@code check} names, if any. */
    static Optional<Validator> validator(String check, String label) {
        String what = label.isBlank() ? "This" : label;
        return switch (check) {
            case "required" -> Optional.of(Validator.of(s -> !s.isBlank(), what + " needs something in it."));
            case "number" -> Optional.of(Validator.of(s -> s.isBlank() || s.strip().matches("-?\\d+(\\.\\d+)?"),
                    what + " should be a number, such as 12 or 3.5."));
            case "email" -> Optional.of(Validator.email());
            default -> Optional.empty();
        };
    }

    private static JComponent labelled(String label, JComponent control, int labelWidth) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setLabelFor(control);
        l.setPreferredSize(new Dimension(labelWidth, l.getPreferredSize().height));
        row.add(l, BorderLayout.WEST);
        row.add(control, BorderLayout.CENTER);
        return row;
    }

    private static JComponent titled(String label, JComponent body) {
        if (label.isBlank()) {
            return body;
        }
        JPanel box = new JPanel(new BorderLayout(0, 4));
        box.setOpaque(false);
        box.add(new JLabel(label), BorderLayout.NORTH);
        box.add(body, BorderLayout.CENTER);
        return box;
    }

    private static JComponent padded(JComponent c) {
        c.setBorder(BorderFactory.createCompoundBorder(c.getBorder() == null ? BorderFactory.createEmptyBorder()
                : c.getBorder(), BorderFactory.createEmptyBorder(2, 0, 2, 0)));
        return c;
    }

    /** How wide the labels need to be, for the widest of them in {@code widgets}. */
    static int labelWidth(List<Widget> widgets) {
        JLabel measure = new JLabel();
        int widest = 60;
        for (Widget w : widgets) {
            if (w.kind() == WidgetKind.FIELD || w.kind() == WidgetKind.CHOICE) {
                measure.setText(w.value("label"));
                widest = Math.max(widest, measure.getPreferredSize().width);
            }
        }
        return Math.min(widest, 220);
    }
}
