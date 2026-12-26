package com.dframework.spring.swing;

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
import javax.swing.UIManager;

import com.dframework.relativity.Pen;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.spring.SpringBackground;
import com.dframework.spring.SpringDrawings;
import com.dframework.spring.SpringPlace;
import com.dframework.spring.SpringText;
import com.dframework.spring.SpringTour;

/**
 * Spring and Spring Boot's screen, for Swing. At the top the four parts; in the middle the part's picture; under
 * it the step, what it says and its line of code, with Back, Next and Start again, all on one screen with no
 * scrolling. Each part keeps its step, so moving between parts never loses the place in the picture.
 */
final class SpringView extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient SpringPlace place = new SpringPlace();
    private final transient List<JToggleButton> partButtons = new ArrayList<>();
    private final WrappedText summary = new WrappedText(" ", Pen.Ink.MUTED);
    private final Drawing picture;
    /** Holds the picture, and says what it shows to a screen reader. */
    private final JPanel pictureBox = new JPanel(new BorderLayout());
    private final JLabel heading = new JLabel(" ");
    private final WrappedText says = new WrappedText(" ", Pen.Ink.TEXT);
    private final WrappedText code = new WrappedText(" ", Pen.Ink.MUTED);
    /** Measure every step's words, so the room under the picture fits the longest and nothing moves. */
    private final WrappedText measureSays = new WrappedText(" ", Pen.Ink.TEXT);
    private final WrappedText measureCode = new WrappedText(" ", Pen.Ink.MUTED);
    private final JButton back = new JButton(SpringText.BACK);
    private final JButton next = new JButton(SpringText.NEXT);
    private final JButton startAgain = new JButton(SpringText.START_AGAIN);
    private final JButton howItWorks = new JButton(SpringBackground.BUTTON);
    /** How many words the picture last had to cut short or leave out. */
    private int cutShort;
    private transient BackgroundWindow background;

    SpringView() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        WrappedText intro = new WrappedText(SpringText.INTRO, Pen.Ink.TEXT);

        JPanel parts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JLabel partsLabel = new JLabel(SpringText.PARTS_LABEL + ":");
        parts.add(partsLabel);
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < place.parts().size(); i++) {
            int index = i;
            JToggleButton button = new JToggleButton(SpringText.partButton(i, place.parts().get(i)));
            button.setToolTipText(SpringText.PARTS_HELP);
            button.addActionListener(e -> choose(index));
            group.add(button);
            partButtons.add(button);
            parts.add(button);
        }
        howItWorks.setToolTipText(SpringBackground.TITLE + ", and where you are");
        JPanel partsRow = new JPanel(new BorderLayout(8, 0));
        partsRow.add(parts, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(howItWorks);
        partsRow.add(right, BorderLayout.EAST);

        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() + 1));
        startAgain.setToolTipText(SpringText.START_AGAIN_HELP);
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
        for (JComponent row : new JComponent[] {intro, partsRow, summary, headingRow}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(row);
            top.add(Box.createVerticalStrut(4));
        }

        picture = new Drawing((pen, w, h) -> cutShort = SpringDrawings.picture(pen, w, h, place.part(), place.step()));
        pictureBox.add(picture, BorderLayout.CENTER);

        Font label = UIManager.getFont("Label.font");
        Font monospaced = new Font(Font.MONOSPACED, Font.PLAIN, label != null ? label.getSize() : 13);
        code.setFont(monospaced);
        measureCode.setFont(monospaced);

        JPanel bottom = new JPanel() {
            private static final long serialVersionUID = 1L;

            /** As tall as the longest step's words and code at this width, so the picture keeps its size. */
            @Override
            public Dimension getPreferredSize() {
                Dimension preferred = super.getPreferredSize();
                Insets in = SpringView.this.getInsets();
                int width = getWidth() > 0 ? getWidth() : SpringView.this.getWidth() - in.left - in.right;
                return width > 0 ? new Dimension(preferred.width, Math.max(preferred.height, room(width))) : preferred;
            }
        };
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        for (JComponent row : new JComponent[] {says, code}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            bottom.add(row);
            bottom.add(Box.createVerticalStrut(4));
        }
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

    /** The height under the picture the longest step's words and code take at {@code width}, with their gaps. */
    private int room(int width) {
        int most = 0;
        for (SpringTour.Part part : place.parts()) {
            for (SpringTour.Step step : part.steps()) {
                measureSays.show(step.text(), null);
                measureCode.show(step.code().map(c -> SpringText.IN_CODE + ": " + c).orElse(" "), null);
                most = Math.max(most, measureSays.heightAt(width) + measureCode.heightAt(width));
            }
        }
        return most + 4 + 8 + 4;
    }

    /** Shows part {@code index}, at the step it was left at. */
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
        partButtons.get(index).setSelected(true);
        summary.show(place.part().summary(), null);
        showStep();
    }

    private void showStep() {
        SpringTour.Step step = place.step();
        heading.setText(SpringText.stepHeading(place));
        says.show(step.text(), null);
        code.show(step.code().map(c -> SpringText.IN_CODE + ": " + c).orElse(" "), null);
        back.setEnabled(place.hasBack());
        next.setEnabled(place.hasNext());
        startAgain.setEnabled(place.hasBack());
        pictureBox.getAccessibleContext().setAccessibleName(SpringText.pictureLabel(place));
        if (background != null && background.isVisible()) {
            background.show(SpringBackground.sections(place));
        }
        picture.repaint();
    }

    /** Opens How it works, or brings it to the front, for where the user is. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(SwingUtilities.getWindowAncestor(this), SpringBackground.TITLE);
        }
        background.show(SpringBackground.sections(place));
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

    SpringPlace place() {
        return place;
    }

    List<JToggleButton> partButtons() {
        return partButtons;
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

    String codeText() {
        return code.text();
    }

    /** How many words the picture last had to cut short or leave out: 0 when everything fitted. */
    int cutShort() {
        return cutShort;
    }

    List<WrappedText> sentences() {
        return List.of(summary, says, code);
    }
}
