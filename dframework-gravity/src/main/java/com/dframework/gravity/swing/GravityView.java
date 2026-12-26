package com.dframework.gravity.swing;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.dframework.gravity.Body;
import com.dframework.gravity.GravityBackground;
import com.dframework.gravity.GravityDrawings;
import com.dframework.gravity.GravityPlace;
import com.dframework.gravity.GravityPlace.Part;
import com.dframework.gravity.GravityRayInput;
import com.dframework.gravity.GravityText;
import com.dframework.gravity.Lift;
import com.dframework.orbits.OrbitHeightInput;
import com.dframework.orbits.OrbitText;
import com.dframework.relativity.Pen;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.field.DTextField;

/**
 * General Relativity's screen, for Swing. At the top the four parts and How it works; under them the part's own
 * choice, its numbers in bold and what it shows; then its two pictures side by side, and its note or formula at the
 * foot, all on one screen with no scrolling. Each part keeps its choice, and the room for the words is the same in
 * every part, so the pictures keep their size moving between them.
 */
final class GravityView extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The starlight slider moves in hundredths of a Sun radius. */
    static final int CLOSEST_STEPS = 100;

    /** The clock's slider moves in steps of 100 kilometres. */
    static final int HEIGHT_STEP = 100_000;

    /** How far the clock's slider goes: 40,000 kilometres, past satellite navigation's satellites. */
    static final int HEIGHT_SLIDER_MOST = 40_000_000;

    private final transient GravityPlace place = new GravityPlace();
    private final transient Map<Part, JToggleButton> partButtons = new EnumMap<>(Part.class);
    private final CardLayout cards = new CardLayout();
    private final JPanel controls = new JPanel(cards);
    private final JToggleButton onEarth = new JToggleButton(GravityText.ON_EARTH);
    private final JToggleButton inRocket = new JToggleButton(GravityText.IN_ROCKET);
    private final JComboBox<Body> body = new JComboBox<>(Body.values());
    private final DTextField closestField = new DTextField("1", 5);
    private final JSlider closestSlider = new JSlider();
    private final JButton toEdge = new JButton(GravityText.TO_EDGE);
    private final DTextField heightField = new DTextField("20,200", 7);
    private final JSlider heightSlider = new JSlider();
    private final JButton toSatnav = new JButton(GravityText.TO_SATNAV);
    private final JButton howItWorks = new JButton(GravityBackground.BUTTON);
    private final WrappedText numbers = new WrappedText(" ", Pen.Ink.TEXT);
    private final WrappedText explain = new WrappedText(" ", Pen.Ink.TEXT);
    private final WrappedText note = new WrappedText(" ", Pen.Ink.MUTED);
    /** Measure every choice's words, so the room for them fits the longest and the pictures don't move. */
    private final WrappedText measureNumbers = new WrappedText(" ", Pen.Ink.TEXT);
    private final WrappedText measureExplain = new WrappedText(" ", Pen.Ink.TEXT);
    private final WrappedText measureNote = new WrappedText(" ", Pen.Ink.MUTED);
    private final Drawing left;
    private final Drawing right;

    /** Why what's typed in the part shown isn't a distance or a height, or empty while it is. */
    private String problem = "";
    private boolean updating;
    private transient BackgroundWindow background;

    GravityView() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        WrappedText intro = new WrappedText(GravityText.INTRO, Pen.Ink.TEXT);

        JPanel parts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        parts.add(new JLabel(GravityText.PARTS_LABEL + ":"));
        ButtonGroup partGroup = new ButtonGroup();
        for (Part part : Part.values()) {
            JToggleButton button = new JToggleButton(GravityText.partButton(part));
            button.setToolTipText(GravityText.partTitle(part) + ". " + GravityText.PARTS_HELP);
            button.addActionListener(e -> choose(part));
            partGroup.add(button);
            partButtons.put(part, button);
            parts.add(button);
        }
        howItWorks.setToolTipText(GravityBackground.TITLE + ", with the numbers for the part you're on");
        JPanel partsRow = new JPanel(new BorderLayout(8, 0));
        partsRow.add(parts, BorderLayout.CENTER);
        JPanel helpBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        helpBox.add(howItWorks);
        partsRow.add(helpBox, BorderLayout.EAST);

        controls.add(liftControls(), Part.EQUIVALENCE.name());
        controls.add(massControls(), Part.CURVED_SPACETIME.name());
        controls.add(lightControls(), Part.LIGHT_BENDING.name());
        controls.add(clockControls(), Part.TIME_DILATION.name());

        Font label = UIManager.getFont("Label.font");
        Font bold = label != null ? label.deriveFont(Font.BOLD, label.getSize2D() + 1)
                : new Font(Font.SANS_SERIF, Font.BOLD, 14);
        numbers.setFont(bold);
        measureNumbers.setFont(bold);

        JPanel words = new JPanel() {
            private static final long serialVersionUID = 1L;

            /** As tall as the longest choice's numbers and words at this width, so the pictures keep their size. */
            @Override
            public Dimension getPreferredSize() {
                Dimension preferred = super.getPreferredSize();
                int width = width(this);
                // Not the words' own height, which is still the last width's while the screen is laid out anew.
                return width > 0 ? new Dimension(preferred.width, wordsRoom(width)) : preferred;
            }
        };
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        for (JComponent row : new JComponent[] {numbers, explain}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            words.add(row);
            words.add(Box.createVerticalStrut(4));
        }
        words.add(Box.createVerticalGlue());

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JComponent row : new JComponent[] {intro, partsRow, controls, words}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(row);
            top.add(Box.createVerticalStrut(4));
        }

        left = new Drawing((pen, w, h) -> GravityDrawings.left(pen, w, h, place));
        right = new Drawing((pen, w, h) -> GravityDrawings.right(pen, w, h, place));
        JPanel pictures = new JPanel(new GridLayout(1, 2, 18, 0));
        pictures.add(left);
        pictures.add(right);

        JPanel foot = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            /** As tall as the longest note at this width. */
            @Override
            public Dimension getPreferredSize() {
                Dimension preferred = super.getPreferredSize();
                int width = width(this);
                return width > 0 ? new Dimension(preferred.width, noteRoom(width)) : preferred;
            }
        };
        foot.add(note, BorderLayout.NORTH);

        add(top, BorderLayout.NORTH);
        add(pictures, BorderLayout.CENTER);
        add(foot, BorderLayout.SOUTH);

        howItWorks.addActionListener(e -> showBackground());
        fitSliders();
        choose(Part.EQUIVALENCE);
    }

    private JPanel liftControls() {
        ButtonGroup group = new ButtonGroup();
        group.add(onEarth);
        group.add(inRocket);
        onEarth.setSelected(true);
        onEarth.addActionListener(e -> chooseLift(Lift.ON_EARTH));
        inRocket.addActionListener(e -> chooseLift(Lift.IN_ROCKET));
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.add(new JLabel(GravityText.LIFT_LABEL + ":"));
        row.add(Box.createHorizontalStrut(6));
        row.add(onEarth);
        row.add(Box.createHorizontalStrut(6));
        row.add(inRocket);
        return row;
    }

    private JPanel massControls() {
        JLabel label = new JLabel(GravityText.MASS_LABEL + ":");
        label.setLabelFor(body);
        body.getAccessibleContext().setAccessibleName(GravityText.MASS_LABEL);
        body.setSelectedItem(place.body());
        body.addActionListener(e -> chooseBody((Body) body.getSelectedItem()));
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.add(label);
        row.add(Box.createHorizontalStrut(6));
        row.add(body);
        return row;
    }

    private JPanel lightControls() {
        JLabel label = new JLabel(GravityText.CLOSEST_LABEL + ":");
        label.setLabelFor(closestField);
        closestField.setValidator(GravityRayInput.validator());
        closestField.setToolTipText(GravityText.CLOSEST_HELP);
        closestField.putClientProperty("JTextField.placeholderText", GravityText.CLOSEST_PROMPT);
        closestField.getAccessibleContext().setAccessibleName(GravityText.CLOSEST_LABEL);
        closestSlider.setToolTipText(GravityText.CLOSEST_HELP);
        closestSlider.getAccessibleContext().setAccessibleName(GravityText.CLOSEST_LABEL);
        toEdge.setToolTipText(GravityText.TO_EDGE_HELP);
        closestField.getDocument().addDocumentListener(onChange(this::typedClosest));
        closestSlider.addChangeListener(e -> draggedClosest());
        toEdge.addActionListener(e -> toSunsEdge());
        return row(closestSlider, toEdge, label, closestField);
    }

    private JPanel clockControls() {
        JLabel label = new JLabel(GravityText.HEIGHT_LABEL + ":");
        label.setLabelFor(heightField);
        heightField.setValidator(OrbitHeightInput.validator());
        heightField.setToolTipText(GravityText.HEIGHT_HELP);
        heightField.putClientProperty("JTextField.placeholderText", GravityText.HEIGHT_PROMPT);
        heightField.getAccessibleContext().setAccessibleName(GravityText.HEIGHT_LABEL);
        heightSlider.setToolTipText(GravityText.HEIGHT_HELP);
        heightSlider.getAccessibleContext().setAccessibleName(GravityText.HEIGHT_LABEL);
        toSatnav.setToolTipText(GravityText.TO_SATNAV_HELP);
        heightField.getDocument().addDocumentListener(onChange(this::typedHeight));
        heightSlider.addChangeListener(e -> draggedHeight());
        toSatnav.addActionListener(e -> toSatnavHeight());
        return row(heightSlider, toSatnav, label, heightField);
    }

    /** The label and field at the left, the slider filling the middle, and the button at the right. */
    private static JPanel row(JSlider slider, JButton button, Component... left) {
        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        for (Component c : left) {
            fields.add(c);
            if (c instanceof JLabel) {
                fields.add(Box.createHorizontalStrut(6));
            }
        }
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.add(fields, BorderLayout.WEST);
        row.add(slider, BorderLayout.CENTER);
        row.add(button, BorderLayout.EAST);
        return row;
    }

    private static DocumentListener onChange(Runnable change) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                change.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                change.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                change.run();
            }
        };
    }

    /** The width the screen was last laid out at. */
    private int laidOutAt = -1;

    /**
     * Lays the screen out so no sentence is cut short; at a new width, twice, because a sentence that now takes fewer
     * lines keeps its old, taller height in the first pass, and the pictures would be a line short until the next.
     */
    @Override
    public void doLayout() {
        WrappedText.layOut(this, super::doLayout);
        if (getWidth() != laidOutAt) {
            laidOutAt = getWidth();
            invalidateAll(this);
            WrappedText.layOut(this, super::doLayout);
        }
    }

    private static void invalidateAll(Component c) {
        c.invalidate();
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                invalidateAll(child);
            }
        }
    }

    /**
     * The width {@code panel} will have: the screen's, inside its border. Not the panel's own, which is still the
     * last width while the screen is laid out at a new one.
     */
    private int width(JComponent panel) {
        Insets in = getInsets();
        return getWidth() > 0 ? getWidth() - in.left - in.right : panel.getWidth();
    }

    /** The height the longest choice's numbers and words take at {@code width}, with their gaps. */
    private int wordsRoom(int width) {
        int most = 0;
        for (GravityPlace each : GravityText.everyChoice()) {
            measureNumbers.show(GravityText.numbers(each), null);
            measureExplain.show(GravityText.explain(each), null);
            most = Math.max(most, measureNumbers.heightAt(width) + measureExplain.heightAt(width));
        }
        return most + 8;
    }

    /** The height the longest note takes at {@code width}. */
    private int noteRoom(int width) {
        int most = 0;
        for (Part part : Part.values()) {
            measureNote.show(GravityText.note(part), null);
            most = Math.max(most, measureNote.heightAt(width));
        }
        return most;
    }

    private static Color errorColour() {
        Color colour = UIManager.getColor("Component.error.focusedBorderColor");
        return colour != null ? colour : new Color(0xD9534F);
    }

    // ---------------------------------------------------------------- moving and choosing

    /** Shows {@code part}, with what was last chosen in it. */
    void choose(Part part) {
        place.choose(part);
        partButtons.get(part).setSelected(true);
        cards.show(controls, part.name());
        problem = switch (part) {
            case LIGHT_BENDING -> GravityRayInput.read(closestField.getText()).problem();
            case TIME_DILATION -> OrbitHeightInput.read(heightField.getText()).problem();
            default -> "";
        };
        refresh();
    }

    /** The next part, or the first after the last. */
    void nextPart() {
        Part[] all = Part.values();
        choose(all[(place.part().ordinal() + 1) % all.length]);
    }

    private void chooseLift(Lift lift) {
        place.lift(lift);
        refresh();
    }

    private void chooseBody(Body chosen) {
        if (chosen != null) {
            place.body(chosen);
            refresh();
        }
    }

    private void typedClosest() {
        if (updating) {
            return;
        }
        GravityRayInput.Result typed = GravityRayInput.read(closestField.getText());
        problem = typed.problem();
        if (typed.isOk()) {
            place.closest(typed.sunRadii().orElseThrow());
            fitSliders();
        }
        refresh();
    }

    private void draggedClosest() {
        if (updating) {
            return;
        }
        double radii = (double) closestSlider.getValue() / CLOSEST_STEPS;
        setText(closestField, String.format(Locale.UK, "%.2f", radii));
        place.closest(radii);
        problem = "";
        refresh();
    }

    private void typedHeight() {
        if (updating) {
            return;
        }
        OrbitHeightInput.Result typed = OrbitHeightInput.read(heightField.getText());
        problem = typed.problem();
        if (typed.isOk()) {
            place.height(typed.metres().orElseThrow());
            fitSliders();
        }
        refresh();
    }

    private void draggedHeight() {
        if (updating) {
            return;
        }
        double metres = (double) heightSlider.getValue() * HEIGHT_STEP;
        setText(heightField, OrbitText.kilometres(metres));
        place.height(metres);
        problem = "";
        refresh();
    }

    /** Starlight grazing the Sun's edge, on the light bending part. */
    void toSunsEdge() {
        choose(Part.LIGHT_BENDING);
        place.closest(GravityPlace.CLOSEST);
        setText(closestField, "1");
        problem = "";
        fitSliders();
        refresh();
    }

    /** The higher clock at satellite navigation's height, on the time dilation part. */
    void toSatnavHeight() {
        choose(Part.TIME_DILATION);
        place.height(GravityPlace.SATNAV_HEIGHT);
        setText(heightField, OrbitText.kilometres(GravityPlace.SATNAV_HEIGHT));
        problem = "";
        fitSliders();
        refresh();
    }

    private void fitSliders() {
        updating = true;
        try {
            closestSlider.setMinimum((int) (GravityPlace.CLOSEST * CLOSEST_STEPS));
            closestSlider.setMaximum((int) (GravityPlace.FURTHEST * CLOSEST_STEPS));
            closestSlider.setValue((int) Math.round(place.closest() * CLOSEST_STEPS));
            heightSlider.setMinimum(0);
            heightSlider.setMaximum(HEIGHT_SLIDER_MOST / HEIGHT_STEP);
            heightSlider.setValue((int) Math.min(heightSlider.getMaximum(), Math.round(place.height() / HEIGHT_STEP)));
        } finally {
            updating = false;
        }
    }

    private void setText(DTextField field, String text) {
        updating = true;
        try {
            field.setText(text);
        } finally {
            updating = false;
        }
    }

    private void refresh() {
        numbers.show(GravityText.numbers(place), null);
        if (problem.isEmpty()) {
            explain.show(GravityText.explain(place), null);
        } else {
            explain.show(problem, errorColour());
        }
        note.show(GravityText.note(place.part()), null);
        if (background != null && background.isVisible()) {
            background.show(GravityBackground.sections(place));
        }
        left.repaint();
        right.repaint();
    }

    /** Opens How it works, or brings it to the front, for the part shown. */
    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(SwingUtilities.getWindowAncestor(this), GravityBackground.TITLE);
        }
        background.show(GravityBackground.sections(place));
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

    // ---------------------------------------------------------------- for the tests

    BackgroundWindow background() {
        return background;
    }

    GravityPlace place() {
        return place;
    }

    Map<Part, JToggleButton> partButtons() {
        return partButtons;
    }

    JToggleButton onEarthButton() {
        return onEarth;
    }

    JToggleButton inRocketButton() {
        return inRocket;
    }

    JComboBox<Body> bodyBox() {
        return body;
    }

    DTextField closestField() {
        return closestField;
    }

    JSlider closestSlider() {
        return closestSlider;
    }

    JButton toEdgeButton() {
        return toEdge;
    }

    DTextField heightField() {
        return heightField;
    }

    JSlider heightSlider() {
        return heightSlider;
    }

    JButton toSatnavButton() {
        return toSatnav;
    }

    JButton howItWorksButton() {
        return howItWorks;
    }

    List<Drawing> drawings() {
        return List.of(left, right);
    }

    String numbersText() {
        return numbers.text();
    }

    String explainText() {
        return explain.text();
    }

    String noteText() {
        return note.text();
    }

    /** Why what's typed isn't a distance or a height, or empty. */
    String problemText() {
        return problem;
    }

    List<WrappedText> sentences() {
        return new ArrayList<>(List.of(numbers, explain, note));
    }
}
