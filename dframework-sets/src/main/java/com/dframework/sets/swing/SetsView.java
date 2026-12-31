package com.dframework.sets.swing;

import com.dframework.learning.Exercise;
import com.dframework.learning.Exercise.Level;
import com.dframework.relativity.Pen;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.sets.Board;
import com.dframework.sets.Board.Command;
import com.dframework.sets.Board.Key;
import com.dframework.sets.Board.Words;
import com.dframework.sets.SetsInfo;
import com.dframework.swing.field.DTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Sets and Numbers, on one screen: the parts, the ideas and exercises, the words, and a picture to play with. */
final class SetsView extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Words and pictures are this much bigger than the rest of DFramework, so they can be read in a recording. */
    private static final float BIGGER = 1.25f;

    private final transient List<Board> boards = Board.all();
    private transient Board board = boards.get(0);

    private final transient List<JToggleButton> partButtons = new ArrayList<>();
    private final JButton reset = new JButton(say("reset"));
    private final JButton howItWorks = new JButton(com.dframework.relativity.RelativityBackground.BUTTON);
    private final JButton back = new JButton("\u2039 " + say("back"));
    private final JButton next = new JButton(say("next") + " \u203a");
    private final JLabel stepLabel = new JLabel();
    private final transient Map<Level, JToggleButton> levelButtons = new EnumMap<>(Level.class);
    private final JPanel parts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    private final Row ideas = new Row();
    private final DTextField narrowest = new DTextField(LEAST_COLUMNS);
    /** Room for a short fraction. A longer answer scrolls as it's typed. */
    private static final int COLUMNS = 8;
    private static final int LEAST_COLUMNS = 3;

    private final JLabel exercisesLabel = new JLabel(say("exercises") + ":");
    private final JLabel answerLabel = new JLabel(say("answer") + ":");
    private final DTextField answer = new DTextField(COLUMNS);
    private final JButton check = new JButton(say("check"));
    private final WrappedText title = new WrappedText("", Pen.Ink.TEXT);
    private final WrappedText text = new WrappedText("", Pen.Ink.TEXT);
    /** The same as those two, never shown, to measure with. */
    private final WrappedText measureTitle = new WrappedText("", Pen.Ink.TEXT);
    private final WrappedText measureText = new WrappedText("", Pen.Ink.TEXT);
    private final Drawing picture = new Drawing((pen, w, h) -> board.paint(pen, w, h));
    private final Drawing side = new Drawing((pen, w, h) -> board.paintSide(pen, w, h));
    private final Row commands = new Row();
    private final WrappedText keys = new WrappedText("", Pen.Ink.MUTED);
    private final WrappedText measureKeys = new WrappedText("", Pen.Ink.MUTED);

    private transient BackgroundWindow background;
    private boolean updating;

    SetsView() {
        super(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        Font font = UIManager.getFont("Label.font");
        Font big = font.deriveFont(font.getSize2D() * BIGGER);
        for (WrappedText each : List.of(text, measureText)) {
            each.setFont(big);
        }
        for (WrappedText each : List.of(title, measureTitle)) {
            each.setFont(big.deriveFont(Font.BOLD, big.getSize2D() * 1.1f));
        }
        picture.setFont(big);
        side.setFont(big);

        add(top(), BorderLayout.NORTH);
        add(pictures(), BorderLayout.CENTER);
        add(foot(), BorderLayout.SOUTH);
        listen();
        refresh();
    }

    private static String say(String name, Object... with) {
        return Board.WORDS.say(name, with);
    }

    // ---- laying out -------------------------------------------------------------------------

    private JComponent top() {
        ButtonGroup one = new ButtonGroup();
        for (int i = 0; i < boards.size(); i++) {
            int part = i;
            JToggleButton button = new JToggleButton(partName(i));
            button.setToolTipText(partName(i) + ". " + say("part help"));
            button.getAccessibleContext().setAccessibleName(partName(i));
            button.addActionListener(e -> choose(part));
            one.add(button);
            partButtons.add(button);
            parts.add(button);
        }
        reset.setToolTipText(say("reset help"));
        right.add(reset);
        right.add(howItWorks);

        ideas.add(back);
        ideas.add(stepLabel);
        ideas.add(next);
        ideas.add(Box.createHorizontalStrut(14));
        ideas.add(exercisesLabel);
        for (Level level : Level.values()) {
            JToggleButton button = new JToggleButton(level.label());
            button.setToolTipText(say("exercise help"));
            button.addActionListener(e -> pick(level));
            levelButtons.put(level, button);
            ideas.add(button);
        }
        ideas.add(Box.createHorizontalStrut(8));
        answerLabel.setLabelFor(answer);
        answer.getAccessibleContext().setAccessibleName(say("answer"));
        ideas.add(answerLabel);
        ideas.add(answer);
        ideas.add(check);

        JPanel words = new JPanel() {
            private static final long serialVersionUID = 1L;

            /** As tall as the longest words at this width, so the picture never moves or changes size. */
            @Override
            public Dimension getPreferredSize() {
                int width = SetsView.this.getWidth() - 24;
                return width > 0 ? new Dimension(super.getPreferredSize().width, room(width)) : super.getPreferredSize();
            }
        };
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        for (JComponent each : List.of(title, text)) {
            each.setAlignmentX(LEFT_ALIGNMENT);
            words.add(each);
        }
        words.add(Box.createVerticalGlue());

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JPanel first = new JPanel(new BorderLayout());
        first.add(parts, BorderLayout.WEST);
        first.add(right, BorderLayout.EAST);
        for (JComponent each : List.of(first, ideas, words)) {
            each.setAlignmentX(LEFT_ALIGNMENT);
            top.add(each);
            top.add(Box.createVerticalStrut(6));
        }
        return top;
    }

    private int room(int width) {
        int most = 0;
        for (Board each : boards) {
            for (Words words : each.everyWords()) {
                measureTitle.show(words.title(), null);
                measureText.show(words.text(), null);
                most = Math.max(most, measureTitle.heightAt(width) + measureText.heightAt(width));
            }
        }
        return most + 2;
    }

    private JComponent pictures() {
        JPanel both = new JPanel(null) {
            private static final long serialVersionUID = 1L;

            @Override
            public void doLayout() {
                int wide = (int) ((getWidth() - 18) * 0.62);
                picture.setBounds(0, 0, wide, getHeight());
                side.setBounds(wide + 18, 0, getWidth() - wide - 18, getHeight());
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(600, 260);
            }
        };
        both.add(picture);
        both.add(side);
        picture.setFocusable(true);
        return both;
    }

    private JComponent foot() {
        JPanel foot = new JPanel(new BorderLayout(0, 6));
        foot.add(commands, BorderLayout.NORTH);
        JPanel below = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            /** As tall as the longest line of keys at this width, for the same reason. */
            @Override
            public Dimension getPreferredSize() {
                int width = SetsView.this.getWidth() - 24;
                int most = 0;
                for (Board each : boards) {
                    for (String line : each.everyKeys()) {
                        measureKeys.show(line, null);
                        most = Math.max(most, measureKeys.heightAt(width));
                    }
                }
                return width > 0 ? new Dimension(super.getPreferredSize().width, most) : super.getPreferredSize();
            }
        };
        below.add(keys, BorderLayout.NORTH);
        foot.add(below, BorderLayout.SOUTH);
        return foot;
    }

    private String partName(int part) {
        return part + 1 + ". " + boards.get(part).title();
    }

    /** In a narrow window, the parts that aren't open are only their numbers, and the rows of buttons take less room. */
    private void fitRows() {
        int width = getWidth() - 24;
        for (int i = 0; i < partButtons.size(); i++) {
            partButtons.get(i).setText(partName(i));
        }
        if (parts.getPreferredSize().width + right.getPreferredSize().width > width) {
            for (int i = 0; i < partButtons.size(); i++) {
                if (boards.get(i) != board) {
                    partButtons.get(i).setText(String.valueOf(i + 1));
                }
            }
        }
        for (JLabel label : List.of(exercisesLabel, stepLabel)) {
            label.setVisible(true);
        }
        answerLabel.setVisible(answer.isVisible());
        answer.setColumns(COLUMNS);
        // Fonts are wider on some computers, so this gives way a little at a time, and stops as soon as the row fits.
        for (JLabel label : List.of(answerLabel, exercisesLabel)) {
            if (ideas.getPreferredSize().width > width) {
                label.setVisible(false);
            }
        }
        for (int columns = COLUMNS - 1; columns >= LEAST_COLUMNS && ideas.getPreferredSize().width > width; columns--) {
            answer.setColumns(columns);
        }
        if (ideas.getPreferredSize().width > width) {
            stepLabel.setVisible(false);
        }
        ideas.rows = rows(width, List.of(back, next, Box.createHorizontalStrut(14), levelButtons.get(Level.START), levelButtons.get(Level.STRETCH),
                levelButtons.get(Level.CHALLENGE), Box.createHorizontalStrut(8), narrowest, check));

        Insets margin = commandRows(width, null) > 1 ? new Insets(2, 4, 2, 4) : null;
        commands.rows = commandRows(width, margin);
        for (AbstractButton each : commandButtons()) {
            each.setMargin(margin);
        }
    }

    /** How many rows the longest set of buttons under the picture takes, whichever part is open. */
    private int commandRows(int width, Insets margin) {
        int most = 1;
        for (Board each : boards) {
            for (List<String> labels : each.everyCommands()) {
                most = Math.max(most, rows(width, labels.stream().map(label -> {
                    JToggleButton button = new JToggleButton(label);
                    button.setMargin(margin);
                    return (Component) button;
                }).toList()));
            }
        }
        return most;
    }

    /** How many rows a {@link Row} would lay these out in. */
    private static int rows(int width, List<Component> each) {
        int rows = 1;
        int x = 0;
        for (Component one : each) {
            int wide = one.getPreferredSize().width;
            if (x > 0 && x + wide > width - 2 * Row.GAP) {
                rows++;
                x = 0;
            }
            x += (x > 0 ? Row.GAP : 0) + wide;
        }
        return rows;
    }

    /**
     * Buttons in a row. Some looks have such wide ones that they need a second, in a narrow window. The room for it is always kept, so
     * the picture never changes size.
     */
    private static final class Row extends JPanel {

        private static final long serialVersionUID = 1L;
        private static final int GAP = 6;

        private int rows = 1;

        Row() {
            super(new FlowLayout(FlowLayout.LEFT, GAP, 0));
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension one = super.getPreferredSize();
            return new Dimension(one.width, one.height * rows);
        }
    }

    @Override
    public void doLayout() {
        fitRows();
        WrappedText.layOut(this, super::doLayout);
        invalidateAll(this);
        WrappedText.layOut(this, super::doLayout);
    }

    private static void invalidateAll(Component c) {
        c.invalidate();
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                invalidateAll(child);
            }
        }
    }

    // ---- what they do -----------------------------------------------------------------------

    private void listen() {
        reset.addActionListener(e -> reset());
        howItWorks.addActionListener(e -> showBackground());
        back.addActionListener(e -> act(() -> board.back()));
        next.addActionListener(e -> nextIdea());
        check.addActionListener(e -> check());
        answer.addActionListener(e -> check());
        answer.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                typed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                typed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                typed();
            }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    picture.requestFocusInWindow();
                    act(() -> board.press(e.getX(), e.getY()));
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    board.drag(e.getX(), e.getY());
                    picture.repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    act(() -> board.release(e.getX(), e.getY()));
                }
            }
        };
        picture.addMouseListener(mouse);
        picture.addMouseMotionListener(mouse);
        picture.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                boards.forEach(each -> each.focus(true));
                picture.repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                boards.forEach(each -> each.focus(false));
                picture.repaint();
            }
        });
        Map.of("LEFT", Key.LEFT, "RIGHT", Key.RIGHT, "UP", Key.UP, "DOWN", Key.DOWN, "SPACE", Key.MOVE, "ENTER", Key.COLOUR).forEach((stroke, key) -> {
            picture.getInputMap().put(KeyStroke.getKeyStroke(stroke), key);
            picture.getActionMap().put(key, new AbstractAction() {
                private static final long serialVersionUID = 1L;

                @Override
                public void actionPerformed(ActionEvent e) {
                    act(() -> board.key(key));
                }
            });
        });
    }

    private void act(Runnable what) {
        what.run();
        refresh();
    }

    void choose(int part) {
        act(() -> board = boards.get(part));
    }

    void nextPart() {
        choose((boards.indexOf(board) + 1) % boards.size());
    }

    void nextIdea() {
        act(() -> board.next());
    }

    void reset() {
        act(() -> board.reset());
    }

    void pick(Level level) {
        act(() -> board.pick(level));
        if (answer.isVisible()) {
            answer.requestFocusInWindow();
        }
    }

    void check() {
        act(() -> board.check());
    }

    private void typed() {
        if (!updating) {
            act(() -> board.practice().type(answer.getText()));
        }
    }

    private void refresh() {
        updating = true;
        try {
            partButtons.get(boards.indexOf(board)).setSelected(true);
            Optional<Exercise> exercise = board.practice().now();
            levelButtons.forEach((level, button) -> button.setSelected(exercise.isPresent() && exercise.get().level() == level));
            back.setEnabled(board.canGoBack());
            next.setEnabled(board.canGoOn());
            stepLabel.setText(board.stepText());
            boolean number = exercise.isPresent() && exercise.get().typed();
            answer.setVisible(number);
            check.setVisible(exercise.isPresent());
            if (!answer.getText().equals(board.practice().typed())) {
                answer.setText(board.practice().typed());
            }
            Words words = board.words();
            title.show(words.title(), null);
            text.show(words.text(), null);
            keys.show(board.keys(), null);
            picture.getAccessibleContext().setAccessibleName(board.title() + ". " + board.keys());
            picture.getAccessibleContext().setAccessibleDescription(board.describe());
            showCommands();
        } finally {
            updating = false;
        }
        revalidate();
        repaint();
    }

    /** Keeps the buttons there are if they're still the right ones, so the one that was pressed keeps the focus. */
    private void showCommands() {
        List<Command> now = board.commands();
        List<String> labels = now.stream().map(Command::label).toList();
        if (!labels.equals(commandButtons().stream().map(AbstractButton::getText).toList())) {
            commands.removeAll();
            for (int i = 0; i < now.size(); i++) {
                int which = i;
                JToggleButton button = new JToggleButton(now.get(i).label());
                button.setToolTipText(now.get(i).help());
                button.addActionListener(e -> act(() -> board.commands().get(which).run().run()));
                commands.add(button);
            }
        }
        for (int i = 0; i < now.size(); i++) {
            commandButtons().get(i).setSelected(now.get(i).on());
        }
    }

    void showBackground() {
        if (background == null) {
            background = new BackgroundWindow(SwingUtilities.getWindowAncestor(this), SetsInfo.BACKGROUND_TITLE);
        }
        background.show(Board.background());
        background.setVisible(true);
        background.toFront();
    }

    void closeBackground() {
        if (background != null) {
            background.dispose();
            background = null;
        }
    }

    // ---- for the tests ----------------------------------------------------------------------

    Board board() {
        return board;
    }

    List<AbstractButton> commandButtons() {
        List<AbstractButton> buttons = new ArrayList<>();
        for (Component each : commands.getComponents()) {
            buttons.add((AbstractButton) each);
        }
        return buttons;
    }

    Drawing picture() {
        return picture;
    }

    Drawing side() {
        return side;
    }

    DTextField answer() {
        return answer;
    }

    String wordsText() {
        return title.text() + "\n" + text.text();
    }

    JButton checkButton() {
        return check;
    }

    List<JToggleButton> partButtons() {
        return partButtons;
    }
}
