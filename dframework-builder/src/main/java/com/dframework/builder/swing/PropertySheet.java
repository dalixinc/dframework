package com.dframework.builder.swing;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.Serial;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import com.dframework.builder.Property;
import com.dframework.swing.util.SwingIcons;

/**
 * The builder's property sheet: a label and a control for each property of what's selected, each change passed on
 * as it's made. Names are passed on when Enter is pressed or the box is left, since renaming changes what refers to
 * them.
 */
final class PropertySheet extends JPanel implements Scrollable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final JLabel title = new JLabel(" ");

    PropertySheet() {
        super(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        title.setFont(title.getFont().deriveFont(Font.BOLD));
    }

    /** Shows only {@code message}, such as "Select a widget on the page". */
    void empty(String message) {
        removeAll();
        JTextArea l = new JTextArea(message);
        l.setEditable(false);
        l.setFocusable(false);
        l.setLineWrap(true);
        l.setWrapStyleWord(true);
        l.setOpaque(false);
        l.setFont(title.getFont().deriveFont(Font.PLAIN));
        l.setEnabled(false);
        GridBagConstraints at = constraints();
        add(l, at);
        filler(at);
        refresh();
    }

    /**
     * Shows {@code properties}.
     *
     * @param heading what's being changed, such as "Field title"
     * @param current each property's value now
     * @param change  called with a property's name and its new value
     * @param choices for a widget or connector property, what can be chosen
     */
    void show(String heading, List<Property> properties, Function<String, String> current,
            BiConsumer<String, String> change, Function<Property, List<String>> choices) {
        removeAll();
        GridBagConstraints at = constraints();
        title.setText(heading);
        add(title, at);
        at.gridy++;
        for (Property p : properties) {
            JLabel label = new JLabel(p.label());
            JComponent control = control(p, current.apply(p.name()), value -> change.accept(p.name(), value), choices);
            label.setLabelFor(control instanceof JScrollPane s ? s.getViewport().getView() : control);
            if (!p.tip().isEmpty()) {
                label.setToolTipText(p.tip());
                control.setToolTipText(p.tip());
            }
            control.getAccessibleContext().setAccessibleName(p.label());
            at.insets = new Insets(8, 0, 2, 0);
            add(label, at);
            at.gridy++;
            at.insets = new Insets(0, 0, 0, 0);
            add(control, at);
            at.gridy++;
        }
        filler(at);
        refresh();
    }

    private JComponent control(Property p, String value, java.util.function.Consumer<String> set,
            Function<Property, List<String>> choices) {
        return switch (p.type()) {
            case TEXT -> {
                JTextField field = new JTextField(value, 8);
                if (p.name().equals("id")) {
                    field.addActionListener(e -> set.accept(field.getText().strip()));
                    field.addFocusListener(new FocusAdapter() {
                        @Override
                        public void focusLost(FocusEvent e) {
                            set.accept(field.getText().strip());
                        }
                    });
                } else {
                    live(field, set);
                }
                yield field;
            }
            case LONG_TEXT -> {
                JTextArea area = new JTextArea(value, p.name().equals("text") ? 3 : 6, 8);
                area.setLineWrap(p.name().equals("text"));
                area.setWrapStyleWord(true);
                if (!p.name().equals("text")) {
                    area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, area.getFont().getSize()));
                }
                live(area, set);
                yield new JScrollPane(area);
            }
            case YES_NO -> {
                JCheckBox box = new JCheckBox("Yes", value.equals("true"));
                box.addActionListener(e -> set.accept(Boolean.toString(box.isSelected())));
                yield box;
            }
            case CHOICE, WIDGET, CONNECTOR -> {
                List<String> options = p.type() == Property.Type.CHOICE ? p.choices() : choices.apply(p);
                JComboBox<String> box = new JComboBox<>(options.toArray(String[]::new));
                if (!options.contains(value)) {
                    box.insertItemAt(value, 0);
                }
                box.setSelectedItem(value);
                if (p.name().equals("icon")) {
                    box.setRenderer(new IconChoice());
                    box.setMaximumRowCount(12);
                }
                box.addActionListener(e -> set.accept(Objects.toString(box.getSelectedItem(), "")));
                yield box;
            }
        };
    }

    private static void live(JTextComponent text, java.util.function.Consumer<String> set) {
        text.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                set.accept(text.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                set.accept(text.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // attributes only
            }
        });
    }

    private static GridBagConstraints constraints() {
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = 0;
        at.gridy = 0;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.anchor = GridBagConstraints.NORTHWEST;
        return at;
    }

    private void filler(GridBagConstraints at) {
        at.weighty = 1;
        add(new JLabel(), at);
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
        return Math.max(16, visible.height - 32);
    }

    /** As wide as the panel it's in, so the boxes fit it and never scroll sideways. */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    private void refresh() {
        revalidate();
        repaint();
    }

    /** Each of DFramework's icons beside its name, so they can be told apart. */
    private static final class IconChoice extends javax.swing.DefaultListCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            setIcon(value == null ? null : SwingIcons.small(value.toString(), 16).orElse(null));
            setIconTextGap(8);
            return this;
        }
    }
}
