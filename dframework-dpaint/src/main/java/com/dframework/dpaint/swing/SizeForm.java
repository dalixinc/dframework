package com.dframework.dpaint.swing;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/** A width and a height, for a new picture or to scale this one. */
final class SizeForm extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient NewSize size;
    final JSpinner width = spinner("Width");
    final JSpinner height = spinner("Height");
    final JRadioButton pixels = new JRadioButton("Pixels", true);
    final JRadioButton percent = new JRadioButton("Percentage");
    final JCheckBox kept = new JCheckBox("Keep the proportions");
    final JCheckBox animation = new JCheckBox("An animation, with frames");
    final JLabel result = new JLabel();
    private boolean setting;

    SizeForm(NewSize size, boolean scaling) {
        super(new GridBagLayout());
        this.size = size;
        ButtonGroup units = new ButtonGroup();
        units.add(pixels);
        units.add(percent);
        kept.setSelected(size.isKept());
        width.addChangeListener(e -> set(() -> size.setWidth(((Number) width.getValue()).doubleValue())));
        height.addChangeListener(e -> set(() -> size.setHeight(((Number) height.getValue()).doubleValue())));
        pixels.addActionListener(e -> set(() -> size.setPercent(false)));
        percent.addActionListener(e -> set(() -> size.setPercent(true)));
        kept.addActionListener(e -> set(() -> size.setKept(kept.isSelected())));

        int row = 0;
        if (scaling) {
            place(pixels, 0, row, 1);
            place(percent, 1, row++, 1);
        }
        place(new JLabel("Width"), 0, row, 1);
        place(width, 1, row++, 1);
        place(new JLabel("Height"), 0, row, 1);
        place(height, 1, row++, 1);
        if (scaling) {
            place(kept, 0, row++, 2);
        } else {
            animation.setSelected(size.isAnimation());
            animation.addActionListener(e -> size.setAnimation(animation.isSelected()));
            place(animation, 0, row++, 2);
        }
        place(result, 0, row, 2);
        set(() -> { });
    }

    private static JSpinner spinner(String name) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(1.0, 0.0, 1_000_000.0, 1.0));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, "0.##");
        editor.getTextField().setColumns(8);
        editor.getTextField().getAccessibleContext().setAccessibleName(name);
        spinner.setEditor(editor);
        return spinner;
    }

    private void place(JComponent part, int column, int row, int across) {
        add(part, new GridBagConstraints(column, row, across, 1, column, 0, GridBagConstraints.LINE_START,
                GridBagConstraints.NONE, new Insets(4, 4, 4, 8), 0, 0));
    }

    private void set(Runnable change) {
        if (setting) {
            return;
        }
        setting = true;
        change.run();
        width.setValue(size.width());
        height.setValue(size.height());
        result.setText(Document.size(size.pixelsWide(), size.pixelsHigh()));
        setting = false;
    }

    /** Takes in anything still being typed. */
    void finish() {
        for (JSpinner spinner : new JSpinner[] {width, height}) {
            try {
                spinner.commitEdit();
            } catch (java.text.ParseException notANumber) {
                // the last number stays
            }
        }
    }
}
