package com.dframework.office.swing;

import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookEditor;
import com.dframework.office.numeri.BookEditor.Move;
import com.dframework.office.numeri.GridDraw;
import com.dframework.office.numeri.Pointing;
import com.dframework.office.numeri.Sheet;
import com.dframework.office.numeri.Sight;
import com.dframework.office.numeri.Sight.Box;
import com.dframework.office.numeri.Sight.Hit;
import com.dframework.office.numeri.Sight.On;
import com.dframework.office.numeri.Sight.Pane;
import com.dframework.office.verba.PageStack;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Rectangle2D;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** A sheet's cells, with their headings, and what's typed in them. The sheet is white in every theme, as it is on paper. */
final class GridView extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final Color SELECTED = new Color(0x1F, 0x6F, 0xD6, 0x2E);
    private static final Color ROUND = new Color(0x1F6FD6);
    /** The wheel goes this many rows. */
    private static final int WHEEL = 3;

    /** How what's typed got there. It decides what the arrow keys do. */
    private enum Typing {
        NONE,
        /** By typing over a cell. An arrow finishes it. */
        OVER,
        /** By F2, a double click or the formula bar. An arrow moves the cursor. */
        WITHIN
    }

    private final transient BookDesk desk;
    final Cells cells = new Cells();
    private final JScrollBar across = new JScrollBar(JScrollBar.HORIZONTAL);
    private final JScrollBar down = new JScrollBar(JScrollBar.VERTICAL);
    /** What's typed over the cell. The formula bar has the same words. */
    final JTextField typing = new JTextField();
    final JTextField formula;
    private final transient Map<BookEditor, Map<String, double[]>> scrolled = new WeakHashMap<>();
    private transient Typing how = Typing.NONE;
    /** Where what's being typed goes, which can be on another sheet than the one that's shown. */
    private transient BookEditor home;
    private int homeSheet;
    private int homeRow;
    private int homeColumn;
    private final transient Pointing pointing = new Pointing();
    private int zoom = 100;
    private boolean setting;

    GridView(BookDesk desk, JTextField formula) {
        super(new BorderLayout());
        this.desk = desk;
        this.formula = formula;
        formula.setDocument(typing.getDocument());
        typing.setBorder(BorderFactory.createLineBorder(ROUND, 2));
        typing.setBackground(Color.WHITE);
        typing.setForeground(Color.BLACK);
        typing.setCaretColor(Color.BLACK);
        typing.setVisible(false);
        typing.setName("typing");
        typing.getAccessibleContext().setAccessibleName("What's in the cell");
        cells.setLayout(null);
        cells.add(typing);
        add(cells, BorderLayout.CENTER);
        add(down, BorderLayout.EAST);
        JPanel under = new JPanel(new BorderLayout());
        under.add(across, BorderLayout.CENTER);
        under.add(javax.swing.Box.createHorizontalStrut(down.getPreferredSize().width), BorderLayout.EAST);
        add(under, BorderLayout.SOUTH);
        across.addAdjustmentListener(e -> scroll());
        down.addAdjustmentListener(e -> scroll());
        typingKeys(typing);
        typingKeys(formula);
        formula.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (how == Typing.NONE && !e.isTemporary()) {
                    begin(null, Typing.WITHIN, false);
                }
            }
        });
        cells.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                refresh();
            }
        });
    }

    private BookEditor editor() {
        return desk.shown().editor();
    }

    double scale() {
        return zoom / 100.0 * PageStack.FULL;
    }

    int percent() {
        return zoom;
    }

    void zoom(int percent) {
        zoom = percent;
        refresh();
        reveal();
    }

    // ---- where it's scrolled to -------------------------------------------------------------

    /** How far, across and down, in points. */
    private double[] place() {
        return scrolled.computeIfAbsent(editor(), each -> new HashMap<>()).computeIfAbsent(editor().shown().name(), each -> new double[2]);
    }

    Sight sight() {
        double[] at = place();
        return Sight.of(editor().shown(), scale(), cells.getWidth(), cells.getHeight(), at[0], at[1]).scrolled(at[0], at[1]);
    }

    private void scroll() {
        if (!setting) {
            place()[0] = across.getValue();
            place()[1] = down.getValue();
            refresh();
        }
    }

    private void scrollTo(Sight sight) {
        place()[0] = sight.left();
        place()[1] = sight.top();
        refresh();
    }

    /** Scrolls to the corner that moves. */
    void reveal() {
        if (cells.getWidth() > 0) {
            scrollTo(sight().showing(editor().toRow(), editor().toColumn()));
        }
    }

    /** Shows what's there now. */
    void refresh() {
        Sight sight = sight();
        setting = true;
        set(across, sight.left(), sight.seen(false), sight.longest(false), Sheet.USUAL_WIDTH);
        set(down, sight.top(), sight.seen(true), sight.longest(true), Sheet.USUAL_HEIGHT);
        setting = false;
        if (how == Typing.NONE) {
            formula.setText(editor().editing());
            formula.setCaretPosition(0);
        } else {
            placeTyping(sight);
        }
        BookEditor editor = editor();
        cells.getAccessibleContext().setAccessibleName(Area.name(editor.row(), editor.column()) + " "
                + editor.book().shown(editor.sheet(), editor.row(), editor.column(), editor.marks()));
        cells.repaint();
    }

    private static void set(JScrollBar bar, double at, double seen, double longest, double step) {
        bar.setValues((int) at, (int) seen, 0, (int) Math.ceil(Math.max(longest, at + seen)));
        bar.setUnitIncrement((int) step);
        bar.setBlockIncrement(Math.max((int) step, (int) (seen - step)));
    }

    // ---- typing -----------------------------------------------------------------------------

    boolean typing() {
        return how != Typing.NONE;
    }

    /** Starts typing in the cell. With no words, what's in it is there to be changed. */
    void edit() {
        begin(null, Typing.WITHIN, true);
    }

    private void begin(String words, Typing now, boolean inCell) {
        BookEditor editor = editor();
        home = editor;
        homeSheet = editor.sheet();
        homeRow = editor.row();
        homeColumn = editor.column();
        String was = editor.editing();
        how = now;
        if (words != null || !typing.getText().equals(was)) {
            typing.setText(words == null ? was : words);
        }
        pointing.stop();
        scrollTo(sight().showing(homeRow, homeColumn));
        typing.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 1).deriveFont((float) (GridDraw.SIZE * scale())));
        typing.setVisible(true);
        placeTyping(sight());
        if (inCell) {
            typing.requestFocusInWindow();
            typing.setCaretPosition(typing.getText().length());
        }
    }

    private void placeTyping(Sight sight) {
        Box box = home == editor() && homeSheet == editor().sheet() ? sight.cell(homeRow, homeColumn) : null;
        if (box == null) {
            if (typing.isFocusOwner()) {
                formula.requestFocusInWindow();   // it goes on there, as the cell is out of sight
            }
            hideTyping();
            return;
        }
        int wide = typing.getFontMetrics(typing.getFont()).stringWidth(typing.getText()) + 16;
        int x = (int) Math.round(box.x()) - 1;
        typing.setBounds(x, (int) Math.round(box.y()) - 1, Math.max((int) box.wide() + 2, Math.min(wide, cells.getWidth() - x)), (int) box.high() + 2);
        typing.setVisible(true);
        typing.validate();
    }

    /** Puts what's typed in its cell. Answers whether there's nothing left to put right. */
    boolean finish() {
        if (how == Typing.NONE) {
            return true;
        }
        String words = typing.getText();
        goHome();
        // What asks takes the focus, which mustn't start this again.
        Typing was = how;
        how = Typing.NONE;
        if (desk.type(words)) {
            end();
            return true;
        }
        how = was;
        typing.setText(words);
        refresh();
        typing.requestFocusInWindow();
        return false;
    }

    /** Leaves the cell as it was. */
    void cancel() {
        if (how != Typing.NONE) {
            goHome();
            end();
        }
    }

    /** It isn't made invisible, as Swing would then give the keys to something else for a moment. */
    private void hideTyping() {
        typing.setBounds(0, 0, 0, 0);
    }

    private void goHome() {
        editor().showSheet(homeSheet);
        if (editor().row() != homeRow || editor().column() != homeColumn) {
            editor().select(homeRow, homeColumn, false);
        }
    }

    private void end() {
        how = Typing.NONE;
        home = null;
        pointing.stop();
        cells.requestFocusInWindow();
        hideTyping();
        refresh();
    }

    private void typingKeys(JTextField field) {
        field.setFocusTraversalKeysEnabled(false);
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                Move move = switch (e.getKeyCode()) {
                    case KeyEvent.VK_UP -> Move.UP;
                    case KeyEvent.VK_DOWN -> Move.DOWN;
                    case KeyEvent.VK_LEFT -> Move.LEFT;
                    case KeyEvent.VK_RIGHT -> Move.RIGHT;
                    default -> null;
                };
                if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_TAB) {
                    e.consume();
                    if (finish()) {
                        editor().next(e.getKeyCode() == KeyEvent.VK_TAB, e.isShiftDown());
                        reveal();
                    }
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    e.consume();
                    cancel();
                } else if (move != null && how == Typing.OVER && e.getModifiersEx() == 0) {
                    e.consume();
                    if (finish()) {
                        editor().move(move, false);
                        reveal();
                    }
                }
            }
        });
        field.getDocument().addDocumentListener(new Changes(() -> {
            if (how != Typing.NONE && home != null) {
                SwingUtilities.invokeLater(() -> {
                    if (how != Typing.NONE) {
                        placeTyping(sight());
                    }
                });
            }
        }));
    }

    /** Runs this whenever the words change. */
    private record Changes(Runnable run) implements DocumentListener {

        @Override
        public void insertUpdate(DocumentEvent e) {
            run.run();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            run.run();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            // only how it looks
        }
    }

    /** Whether another sheet can be looked at, to point at its cells, before what's typed is finished. */
    boolean canPointElsewhere() {
        return how != Typing.NONE && home == editor() && typing.getText().startsWith("=");
    }

    // ---- the cells --------------------------------------------------------------------------

    /** Where they're drawn, and what the mouse and the keys do. */
    final class Cells extends JPanel {
        private static final long serialVersionUID = 1L;

        Cells() {
            setName("cells");
            setFocusable(true);
            setFocusTraversalKeysEnabled(false);   // Tab goes to the next cell
            setOpaque(true);
            setBackground(Color.WHITE);
            Mouse mouse = new Mouse();
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addMouseWheelListener(mouse);
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyTyped(KeyEvent e) {
                    boolean command = (e.isControlDown() || e.isMetaDown()) && !e.isAltGraphDown() && !(e.isControlDown() && e.isAltDown());
                    if (!command && e.getKeyChar() >= ' ' && e.getKeyChar() != KeyEvent.CHAR_UNDEFINED && e.getKeyChar() != KeyEvent.VK_DELETE) {
                        e.consume();
                        if (how == Typing.NONE) {
                            begin(String.valueOf(e.getKeyChar()), Typing.OVER, true);
                        } else {
                            typing.replaceSelection(String.valueOf(e.getKeyChar()));   // the focus is on its way there
                        }
                    }
                }
            });
            keys();
            addFocusListener(new FocusListener() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(600, 400);
        }

        private void keys() {
            int ctrl = Keys.shortcut();
            arrow(KeyEvent.VK_UP, Move.UP, Move.FAR_UP, ctrl);
            arrow(KeyEvent.VK_DOWN, Move.DOWN, Move.FAR_DOWN, ctrl);
            arrow(KeyEvent.VK_LEFT, Move.LEFT, Move.FAR_LEFT, ctrl);
            arrow(KeyEvent.VK_RIGHT, Move.RIGHT, Move.FAR_RIGHT, ctrl);
            for (int shift : new int[] {0, InputEvent.SHIFT_DOWN_MASK}) {
                boolean more = shift != 0;
                key(KeyEvent.VK_HOME, shift, () -> editor().home(false, more));
                key(KeyEvent.VK_HOME, shift | ctrl, () -> editor().home(true, more));
                key(KeyEvent.VK_END, shift | ctrl, () -> editor().end(more));
                key(KeyEvent.VK_PAGE_UP, shift, () -> editor().movePage(-sight().screen(), more));
                key(KeyEvent.VK_PAGE_DOWN, shift, () -> editor().movePage(sight().screen(), more));
                key(KeyEvent.VK_ENTER, shift, () -> editor().next(false, more));
                key(KeyEvent.VK_TAB, shift, () -> editor().next(true, more));
            }
            key(KeyEvent.VK_SPACE, InputEvent.CTRL_DOWN_MASK, () -> editor().selectColumns(editor().column(), false));
            Keys.bind(this, WHEN_FOCUSED, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), () -> editor().letGo());
        }

        private void arrow(int code, Move near, Move far, int ctrl) {
            for (int shift : new int[] {0, InputEvent.SHIFT_DOWN_MASK}) {
                key(code, shift, () -> editor().move(near, shift != 0));
                key(code, shift | ctrl, () -> editor().move(far, shift != 0));
            }
        }

        private void key(int code, int modifiers, Runnable run) {
            Keys.bind(this, WHEN_FOCUSED, KeyStroke.getKeyStroke(code, modifiers), () -> {
                run.run();
                reveal();
            });
        }

        // ---- drawing ------------------------------------------------------------------------

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Sight sight = sight();
            BookEditor editor = editor();
            GridDraw draw = new GridDraw(editor.book(), editor.sheet(), editor.marks());
            for (Pane pane : sight.panes()) {
                Graphics2D on = (Graphics2D) g.create();
                on.clip(shape(pane.box()));
                on.translate(pane.x(), pane.y());
                on.scale(sight.scale(), sight.scale());
                draw.draw(pane.area(), true, new SwingPen(on, (data, wide, high) -> null));
                on.dispose();
                on = (Graphics2D) g.create();
                on.clip(shape(pane.box()));
                selected(on, sight, pane, editor);
                on.dispose();
            }
            headings(g, sight, editor);
            g.dispose();
        }

        private void selected(Graphics2D g, Sight sight, Pane pane, BookEditor editor) {
            Area area = editor.area();
            Area holding = editor.holding();
            if (area.meets(pane.area())) {
                // Only as much as can be seen, as a whole column is very long.
                Box box = sight.box(pane, area);
                if (area.size() > 1) {
                    java.awt.geom.Area shade = new java.awt.geom.Area(seen(box));
                    shade.subtract(new java.awt.geom.Area(shape(sight.box(pane, Area.of(editor.row(), editor.column())))));
                    g.setColor(SELECTED);
                    g.fill(shade);
                }
                g.setColor(ROUND);
                g.setStroke(new BasicStroke(2));
                g.draw(seen(box));
            }
            if (holding != null && holding.meets(pane.area())) {
                g.setColor(ROUND);
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {5, 3}, 0));
                g.draw(seen(sight.box(pane, holding)));
            }
        }

        private Rectangle2D seen(Box box) {
            double x = Math.max(box.x(), -10);
            double y = Math.max(box.y(), -10);
            return new Rectangle2D.Double(x, y, Math.min(box.x() + box.wide(), getWidth() + 10) - x, Math.min(box.y() + box.high(), getHeight() + 10) - y);
        }

        private static Rectangle2D shape(Box box) {
            return new Rectangle2D.Double(box.x(), box.y(), box.wide(), box.high());
        }

        private void headings(Graphics2D g, Sight sight, BookEditor editor) {
            Color back = UIManager.getColor("Panel.background");
            Color fore = UIManager.getColor("Panel.foreground");
            back = back == null ? Color.LIGHT_GRAY : back;
            fore = fore == null ? Color.BLACK : fore;
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 1).deriveFont((float) (9 * sight.scale())));
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(back);
            g.fill(new Rectangle2D.Double(0, 0, getWidth(), sight.headHigh()));
            g.fill(new Rectangle2D.Double(0, 0, sight.headWide(), getHeight()));
            for (Pane pane : sight.panes()) {
                Box box = pane.box();
                if (box.y() <= sight.headHigh() + 0.01) {
                    for (int column = pane.area().left(); column <= pane.area().right(); column++) {
                        Box cell = sight.box(pane, Area.of(pane.area().top(), column));
                        heading(g, new Box(cell.x(), 0, cell.wide(), sight.headHigh()), new Box(box.x(), 0, box.wide(), sight.headHigh()), Area.column(column),
                                column >= editor.area().left() && column <= editor.area().right(), fore);
                    }
                }
                if (box.x() <= sight.headWide() + 0.01) {
                    for (int row = pane.area().top(); row <= pane.area().bottom(); row++) {
                        Box cell = sight.box(pane, Area.of(row, pane.area().left()));
                        heading(g, new Box(0, cell.y(), sight.headWide(), cell.high()), new Box(0, box.y(), sight.headWide(), box.high()), String.valueOf(row + 1),
                                row >= editor.area().top() && row <= editor.area().bottom(), fore);
                    }
                }
            }
            g.setColor(new Color(0x808080));
            Sheet sheet = editor.shown();
            Box last = sight.panes().getLast().box();   // the part that scrolls
            if (sheet.frozenRows() > 0) {
                g.fill(new Rectangle2D.Double(0, last.y() - 1, getWidth(), 1.5));
            }
            if (sheet.frozenColumns() > 0) {
                g.fill(new Rectangle2D.Double(last.x() - 1, 0, 1.5, getHeight()));
            }
        }

        private static void heading(Graphics2D all, Box box, Box within, String words, boolean selected, Color fore) {
            Graphics2D g = (Graphics2D) all.create();
            g.clip(shape(within));
            g.clip(shape(box));
            if (selected) {
                g.setColor(new Color(ROUND.getRed(), ROUND.getGreen(), ROUND.getBlue(), 70));
                g.fill(shape(box));
            }
            g.setColor(new Color(fore.getRed(), fore.getGreen(), fore.getBlue(), 60));
            g.fill(new Rectangle2D.Double(box.x() + box.wide() - 1, box.y(), 1, box.high()));
            g.fill(new Rectangle2D.Double(box.x(), box.y() + box.high() - 1, box.wide(), 1));
            g.setColor(fore);
            FontMetrics metrics = g.getFontMetrics();
            g.drawString(words, (float) (box.x() + (box.wide() - metrics.stringWidth(words)) / 2),
                    (float) (box.y() + (box.high() + metrics.getAscent() - metrics.getDescent()) / 2));
            g.dispose();
        }

        // ---- the mouse ----------------------------------------------------------------------

        private final class Mouse extends MouseAdapter {
            private Hit from;
            private double pressedAt;
            private double sizeWas;
            private boolean points;

            @Override
            public void mousePressed(MouseEvent e) {
                Sight sight = sight();
                Hit hit = sight.at(e.getX(), e.getY());
                from = null;
                points = false;
                if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger()) {
                    if (finish() && !within(hit)) {
                        select(hit, false);
                    }
                    requestFocusInWindow();
                    return;
                }
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                if (hit.on() == On.CELL && canPointElsewhere()) {
                    JTextField at = typing.isFocusOwner() ? typing : formula;
                    String sheet = editor().sheet() == homeSheet ? null : editor().shown().name();
                    Pointing.Text put = pointing.start(new Pointing.Text(at.getText(), at.getCaretPosition()), sheet, hit.row(), hit.column());
                    if (put != null) {
                        put(at, put);
                        from = hit;
                        points = true;
                        return;
                    }
                }
                if (!finish()) {
                    return;
                }
                requestFocusInWindow();
                from = hit;
                boolean edge = hit.on() == On.COLUMN_EDGE || hit.on() == On.ROW_EDGE;
                if (edge) {
                    pressedAt = hit.on() == On.COLUMN_EDGE ? e.getX() : e.getY();
                    sizeWas = hit.on() == On.COLUMN_EDGE ? sight.columns().size(hit.column()) : sight.rows().size(hit.row());
                    if (e.getClickCount() == 2) {
                        from = null;
                        if (hit.on() == On.COLUMN_EDGE) {
                            boolean all = editor().area().wholeColumns() && editor().area().contains(0, hit.column());
                            editor().fit(all ? editor().area().left() : hit.column(), all ? editor().area().right() : hit.column());
                        } else {
                            editor().height(hit.row(), hit.row(), null);
                        }
                    }
                } else if (e.getClickCount() == 2 && hit.on() == On.CELL) {
                    from = null;
                    edit();
                } else {
                    select(hit, e.isShiftDown());
                }
            }

            private boolean within(Hit hit) {
                Area area = editor().area();
                return switch (hit.on()) {
                    case CELL -> area.contains(hit.row(), hit.column());
                    case ROW, ROW_EDGE -> area.wholeRows() && area.contains(hit.row(), 0);
                    case COLUMN, COLUMN_EDGE -> area.wholeColumns() && area.contains(0, hit.column());
                    case CORNER -> area.wholeRows() && area.wholeColumns();
                };
            }

            private void select(Hit hit, boolean more) {
                switch (hit.on()) {
                    case CELL -> editor().select(hit.row(), hit.column(), more);
                    case ROW, ROW_EDGE -> editor().selectRows(hit.row(), more);
                    case COLUMN, COLUMN_EDGE -> editor().selectColumns(hit.column(), more);
                    case CORNER -> editor().selectAll();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (from == null || !SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                Hit to = sight().nearest(e.getX(), e.getY());
                if (points) {
                    put(typing.isFocusOwner() ? typing : formula, pointing.drag(to.row(), to.column()));
                    return;
                }
                switch (from.on()) {
                    case CELL -> {
                        editor().select(to.row(), to.column(), true);
                        reveal();
                    }
                    case ROW -> editor().selectRows(to.row(), true);
                    case COLUMN -> editor().selectColumns(to.column(), true);
                    default -> {
                        // The edge is moved when it's let go, as one change.
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (from == null) {
                    return;
                }
                BookEditor editor = editor();
                Area area = editor.area();
                double moved = ((from.on() == On.COLUMN_EDGE ? e.getX() : e.getY()) - pressedAt) / scale();
                if (from.on() == On.COLUMN_EDGE && Math.abs(moved) > 0.5) {
                    boolean all = area.wholeColumns() && area.contains(0, from.column());
                    editor.width(all ? area.left() : from.column(), all ? area.right() : from.column(), sizeWas + moved);
                } else if (from.on() == On.ROW_EDGE && Math.abs(moved) > 0.5) {
                    boolean all = area.wholeRows() && area.contains(from.row(), 0);
                    editor.height(all ? area.top() : from.row(), all ? area.bottom() : from.row(), sizeWas + moved);
                }
                from = null;
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(switch (sight().at(e.getX(), e.getY()).on()) {
                    case COLUMN_EDGE -> Cursor.E_RESIZE_CURSOR;
                    case ROW_EDGE -> Cursor.S_RESIZE_CURSOR;
                    default -> Cursor.DEFAULT_CURSOR;
                }));
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if ((e.getModifiersEx() & Keys.shortcut()) != 0) {
                    getParent().dispatchEvent(SwingUtilities.convertMouseEvent(Cells.this, e, getParent()));
                    return;
                }
                double by = e.getPreciseWheelRotation() * WHEEL;
                Sight sight = sight();
                scrollTo(e.isShiftDown() ? sight.scrolled(sight.left() + by * Sheet.USUAL_WIDTH / 2, sight.top()) : sight.scrolled(sight.left(), sight.top() + by * Sheet.USUAL_HEIGHT));
            }
        }

        private void put(JTextField field, Pointing.Text text) {
            field.setText(text.words());
            field.setCaretPosition(text.caret());
        }
    }
}
