package com.dframework.dpaint.swing;

import com.dframework.dpaint.Timing;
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

/** How long frames are shown, and how often an animation repeats. */
final class TimingForm extends JPanel {

    private static final long serialVersionUID = 1L;

    final JSpinner seconds;
    final JCheckBox every = new JCheckBox("Show every frame for this long");
    final JSpinner percent;
    final JRadioButton forever = new JRadioButton("For ever");
    final JRadioButton some = new JRadioButton("This many times after the first");
    final JSpinner times;

    TimingForm(Timing now, boolean several) {
        super(new GridBagLayout());
        seconds = spinner(new SpinnerNumberModel(now.seconds(), Timing.SHORTEST, Timing.LONGEST, 0.05), "0.##", "Show this frame for, in seconds");
        percent = spinner(new SpinnerNumberModel(now.percent(), Timing.SLOWEST, Timing.FASTEST, 10), "0", "Speed of the whole animation, as a percentage");
        times = spinner(new SpinnerNumberModel(now.times(), 0, Timing.MOST_TIMES, 1), "0", "Times it repeats");
        every.setSelected(now.every());
        every.setEnabled(several);
        ButtonGroup repeats = new ButtonGroup();
        repeats.add(forever);
        repeats.add(some);
        (now.forever() ? forever : some).setSelected(true);
        times.setEnabled(!now.forever());
        some.addItemListener(e -> times.setEnabled(some.isSelected()));

        place(new JLabel("Show this frame for"), 0, 0, 1);
        place(seconds, 1, 0, 1);
        place(new JLabel("seconds"), 2, 0, 1);
        place(every, 0, 1, 3);
        place(new JLabel("Speed of the whole animation"), 0, 2, 1);
        place(percent, 1, 2, 1);
        place(new JLabel("% (200 is twice as fast)"), 2, 2, 1);
        place(new JLabel("Repeat it"), 0, 3, 1);
        place(forever, 0, 4, 3);
        place(some, 0, 5, 1);
        place(times, 1, 5, 1);
    }

    private static JSpinner spinner(SpinnerNumberModel model, String format, String name) {
        JSpinner spinner = new JSpinner(model);
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, format);
        editor.getTextField().setColumns(6);
        editor.getTextField().getAccessibleContext().setAccessibleName(name);
        spinner.setEditor(editor);
        return spinner;
    }

    private void place(JComponent part, int column, int row, int across) {
        add(part, new GridBagConstraints(column, row, across, 1, 0, 0, GridBagConstraints.LINE_START,
                GridBagConstraints.NONE, new Insets(4, 4, 4, 8), 0, 0));
    }

    /** What's chosen, with anything still being typed. */
    Timing timing() {
        for (JSpinner spinner : new JSpinner[] {seconds, percent, times}) {
            try {
                spinner.commitEdit();
            } catch (java.text.ParseException notANumber) {
                // the last number stays
            }
        }
        return new Timing(((Number) seconds.getValue()).doubleValue(), every.isSelected(), ((Number) percent.getValue()).intValue(),
                forever.isSelected(), ((Number) times.getValue()).intValue());
    }
}
