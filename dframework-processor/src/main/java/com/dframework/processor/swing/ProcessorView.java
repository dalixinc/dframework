package com.dframework.processor.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;

import com.dframework.processor.Processor;
import com.dframework.processor.ProcessorBackground;
import com.dframework.processor.ProcessorDrawings;
import com.dframework.processor.ProcessorPlace;
import com.dframework.processor.ProcessorText;
import com.dframework.relativity.Pen;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;

/**
 * How a Processor Works' screen, for Swing. At the top the choices: the whole program, or one instruction; in the
 * middle the processor and memory, with the stage shown lit; under it what just happened, all on one screen with no
 * scrolling. Back, Next and Start again sit above the picture, so they stay put from step to step. Each choice keeps
 * its step, so moving between them never loses the place.
 */
final class ProcessorView extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient ProcessorPlace place = new ProcessorPlace();
    private final transient List<JToggleButton> choiceButtons = new ArrayList<>();
    private final Drawing picture;
    /** Holds the picture, and says what it shows to a screen reader. */
    private final JPanel pictureBox = new JPanel(new BorderLayout());
    private final JLabel heading = new JLabel(" ");
    private final WrappedText says = new WrappedText(" ", Pen.Ink.TEXT);
    /** Measures every step's words, so the room under the picture fits the longest and nothing moves. */
    private final WrappedText measure = new WrappedText(" ", Pen.Ink.TEXT);
    private final JButton back = new JButton(ProcessorText.BACK);
    private final JButton next = new JButton(ProcessorText.NEXT);
    private final JButton startAgain = new JButton(ProcessorText.START_AGAIN);
    private final JButton howItWorks = new JButton(ProcessorBackground.BUTTON);
    /** How many words the picture last had to cut short or leave out. */
    private int cutShort;
    private transient BackgroundWindow background;

    ProcessorView() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        WrappedText intro = new WrappedText(ProcessorText.INTRO, Pen.Ink.TEXT);

        JPanel choices = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        choices.add(new JLabel(ProcessorText.CHOICES_LABEL + ":"));
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < place.choices().size(); i++) {
            int index = i;
            Processor.Choice choice = place.choices().get(i);
            JToggleButton button = new JToggleButton(ProcessorText.choiceButton(choice));
            button.setToolTipText(choice.help() + ". " + ProcessorText.CHOICES_HELP);
            button.addActionListener(e -> choose(index));
            group.add(button);
            choiceButtons.add(button);
            choices.add(button);
        }
        howItWorks.setToolTipText(ProcessorBackground.TITLE + ", and where you are");
        JPanel choicesRow = new JPanel(new BorderLayout(8, 0));
        choicesRow.add(choices, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(howItWorks);
        choicesRow.add(right, BorderLayout.EAST);

        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() + 1));
        startAgain.setToolTipText(ProcessorText.START_AGAIN_HELP);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(back);
        buttons.add(next);
        buttons.add(startAgain);
        // Above the picture, so Back and Next stay where they are, however long a step's words.
        JPanel headingRow = new JPanel(new BorderLayout(8, 0));
        headingRow.add(heading, BorderLayout.CENTER);
        headingRow.add(buttons, BorderLayout.EAST);

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent row : new JComponent[] {intro, choicesRow, headingRow}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(row);
            top.add(Box.createVerticalStrut(4));
        }

        picture = new Drawing((pen, w, h) -> cutShort = ProcessorDrawings.picture(pen, w, h, place.step()));
        pictureBox.add(picture, BorderLayout.CENTER);

        JPanel bottom = new JPanel() {
            private static final long serialVersionUID = 1L;

            /** As tall as the longest step's words at this width, so the picture keeps its size. */
            @Override
            public Dimension getPreferredSize() {
                Dimension preferred = super.getPreferredSize();
                Insets in = ProcessorView.this.getInsets();
                int width = getWidth() > 0 ? getWidth() : ProcessorView.this.getWidth() - in.left - in.right;
                return width > 0 ? new Dimension(preferred.width, Math.max(preferred.height, room(width))) : preferred;
            }
        };
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        says.setAlignmentX(Component.LEFT_ALIGNMENT);
        bottom.add(says);
        bottom.add(Box.createVerticalGlue());

        add(top, BorderLayout.NORTH);
        add(pictureBox, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        back.addActionListener(e -> back());
        next.addActionListener(e -> next());
        startAgain.addActionListener(e -> startAgain());
        howItWorks.addActionListener(e -> showBackground());
        show(0);
    }

    @Override
    public void doLayout() {
        WrappedText.layOut(this, super::doLayout);
    }

    /** The height under the picture the longest step's words take at {@code width}, with their gap. */
    private int room(int width) {
        int most = 0;
        for (Processor.Choice choice : place.choices()) {
            for (Processor.Step step : choice.steps()) {
                measure.show(step.says(), null);
                most = Math.max(most, measure.heightAt(width));
            }
        }
        return most + 4 + 4;
    }

    /** Shows choice {@code index}, at the step it was left at. */
    void choose(int index) {
        place.choose(index);
        show(index);
    }

    void next() {
        place.next();
        showStep();
    }

    void back() {
        place.back();
        showStep();
    }

    void startAgain() {
        place.startAgain();
        showStep();
    }

    private void show(int index) {
        choiceButtons.get(index).setSelected(true);
        showStep();
    }

    private void showStep() {
        heading.setText(ProcessorText.stepHeading(place));
        says.show(place.step().says(), null);
        back.setEnabled(place.hasBack());
        next.setEnabled(place.hasNext());
        startAgain.setEnabled(place.hasBack());
        pictureBox.getAccessibleContext().setAccessibleName(ProcessorText.pictureLabel(place));
        if (background != null && background.isVisible()) {
            background.show(ProcessorBackground.sections(place));
        }
        picture.repaint();
    }

    /** Opens How it works, or brings it to the front, for where the user is. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(SwingUtilities.getWindowAncestor(this), ProcessorBackground.TITLE);
        }
        background.show(ProcessorBackground.sections(place));
        background.setVisible(true);
        background.toFront();
    }

    /** Closes How it works, if it's open, when the screen goes. */
    void closeBackground() {
        if (background != null) {
            background.dispose();
            background = null;
        }
    }

    BackgroundWindow background() {
        return background;
    }

    ProcessorPlace place() {
        return place;
    }

    List<JToggleButton> choiceButtons() {
        return choiceButtons;
    }

    JButton backButton() {
        return back;
    }

    JButton nextButton() {
        return next;
    }

    JButton startAgainButton() {
        return startAgain;
    }

    JButton howItWorksButton() {
        return howItWorks;
    }

    Drawing picture() {
        return picture;
    }

    /** What the picture shows, as a screen reader hears it. */
    String pictureLabel() {
        return pictureBox.getAccessibleContext().getAccessibleName();
    }

    String headingText() {
        return heading.getText();
    }

    String saysText() {
        return says.text();
    }

    /** How many words the picture last had to cut short or leave out: 0 when everything fitted. */
    int cutShort() {
        return cutShort;
    }
}
