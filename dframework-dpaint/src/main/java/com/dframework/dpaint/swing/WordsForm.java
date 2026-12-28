package com.dframework.dpaint.swing;

import com.dframework.dpaint.Words;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.KeyboardFocusManager;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Words to put on the picture, and how they look. */
final class WordsForm extends JPanel {

    private static final long serialVersionUID = 1L;

    final JTextArea text = new JTextArea(4, 26);
    final JComboBox<String> font;
    final JSpinner size;
    final JCheckBox bold;
    final JCheckBox italic;

    final JSpinner outline;
    final ColourButton outlineColour;
    /** The picture shows them once the typing rests. */
    private final Timer soon;

    WordsForm(Words last, Consumer<Words> show, IntFunction<Integer> chooser) {
        super(new BorderLayout(0, 8));
        soon = new Timer(40, e -> show.accept(words()));
        soon.setRepeats(false);
        outline = new JSpinner(new SpinnerNumberModel(last.outline(), 0, Words.THICKEST_OUTLINE, 1));
        outline.getAccessibleContext().setAccessibleName("Outline, in pixels");
        outline.setToolTipText("How thick a line to draw round each letter, or 0 for none");
        outlineColour = new ColourButton("The outline's colour", last.outlineColour(), chooser, soon::restart);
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
        JPanel line = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        line.add(new JLabel("Outline"));
        line.add(outline);
        line.add(new JLabel("pixels"));
        line.add(outlineColour);
        JPanel top = new JPanel(new GridLayout(0, 1, 0, 6));
        top.add(look);
        top.add(line);
        add(top, BorderLayout.NORTH);
        add(new JScrollPane(text), BorderLayout.CENTER);
        add(new JLabel("They're in the chosen colour. You can drag them into place."), BorderLayout.SOUTH);
        font.addActionListener(e -> look());
        bold.addActionListener(e -> look());
        italic.addActionListener(e -> look());
        size.addChangeListener(e -> soon.restart());
        outline.addChangeListener(e -> soon.restart());
        text.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                soon.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                soon.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                soon.restart();
            }
        });
        look();
        soon.stop();
    }

    void stop() {
        soon.stop();
    }

    /** The words are typed in the font they'll have, at a size that's easy to read. */
    private void look() {
        Font usual = new JTextArea().getFont();
        text.setFont(words().asFont(Math.max(18, usual.getSize2D())));
        soon.restart();
    }

    Words words() {
        return new Words(text.getText(), (String) font.getSelectedItem(), (Integer) size.getValue(), bold.isSelected(),
                italic.isSelected(), (Integer) outline.getValue(), outlineColour.colour());
    }
}
