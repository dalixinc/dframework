package com.dframework.dpaint.swing;

import com.dframework.dpaint.Words;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.KeyboardFocusManager;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;

/** Words to put on the picture, and how they look. */
final class WordsForm extends JPanel {

    private static final long serialVersionUID = 1L;

    final JTextArea text = new JTextArea(4, 26);
    final JComboBox<String> font;
    final JSpinner size;
    final JCheckBox bold;
    final JCheckBox italic;

    WordsForm(Words last) {
        super(new BorderLayout(0, 8));
        font = new JComboBox<>(Words.fonts().toArray(String[]::new));
        font.setSelectedItem(last.font());
        font.setPrototypeDisplayValue("A font with a long name");
        size = new JSpinner(new SpinnerNumberModel(last.size(), Words.SMALLEST, Words.LARGEST, 1));
        bold = new JCheckBox("Bold", last.bold());
        italic = new JCheckBox("Italic", last.italic());
        text.getAccessibleContext().setAccessibleName("Words");
        font.getAccessibleContext().setAccessibleName("Font");
        size.getAccessibleContext().setAccessibleName("Size, in pixels");
        text.setLineWrap(false);
        // Tab goes on to the next thing, rather than into the words.
        text.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        text.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);

        JPanel look = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        look.add(font);
        look.add(size);
        look.add(new JLabel("pixels"));
        look.add(bold);
        look.add(italic);
        add(look, BorderLayout.NORTH);
        add(new JScrollPane(text), BorderLayout.CENTER);
        add(new JLabel("They're in the chosen colour. You can drag them into place."), BorderLayout.SOUTH);
        font.addActionListener(e -> look());
        bold.addActionListener(e -> look());
        italic.addActionListener(e -> look());
        look();
    }

    /** The words are typed in the font they'll have, at a size that's easy to read. */
    private void look() {
        Font usual = new JTextArea().getFont();
        text.setFont(words().asFont(Math.max(18, usual.getSize2D())));
    }

    Words words() {
        return new Words(text.getText(), (String) font.getSelectedItem(), (Integer) size.getValue(), bold.isSelected(),
                italic.isSelected());
    }
}
