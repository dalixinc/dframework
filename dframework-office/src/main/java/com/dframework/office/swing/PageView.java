package com.dframework.office.swing;

import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.Editor.Move;
import com.dframework.office.verba.PageLayout;
import com.dframework.office.verba.PageLayout.Box;
import com.dframework.office.verba.PageStack;
import com.dframework.office.verba.PictureCache;
import com.dframework.office.verba.Pointer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextHitInfo;
import java.awt.geom.Rectangle2D;
import java.awt.im.InputMethodRequests;
import java.awt.image.BufferedImage;
import java.text.AttributedCharacterIterator;
import java.text.AttributedString;
import java.text.CharacterIterator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.accessibility.AccessibleStateSet;
import javax.accessibility.AccessibleText;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.text.AttributeSet;
import javax.swing.text.SimpleAttributeSet;

/** The pages of one document, to read and write on. Only what's showing is drawn. */
final class PageView extends JComponent implements Scrollable, Accessible {

    private static final long serialVersionUID = 1L;

    private static final Color SELECTED = new Color(0x33, 0x80, 0xFF, 75);
    private static final Color HOLD = new Color(0x1F, 0x6F, 0xEB);
    private static final int BLINK = 530;
    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    private transient Editor editor;
    private transient Pointer pointer;
    private final transient PictureCache<BufferedImage> pictures = new PictureCache<>(image -> image, SwingUtilities::invokeLater, this::repaint);
    private final transient Set<Editor> watched = new HashSet<>();
    private final Timer blink = new Timer(BLINK, e -> blink());
    private boolean lit = true;
    /** Percent, or 0 for as large as fits. */
    private int zoom;
    /** What an input method is still putting together, such as Japanese. */
    private String composing = "";
    private int drawnCaret = -1;

    PageView(Editor first, Consumer<Clipped> dropped) {
        setName("page");
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);   // Tab is for the document
        setOpaque(true);
        setTransferHandler(new PageTransfer(() -> editor.selected() ? editor.copied() : null, dropped, false));
        keys();
        MouseAdapter mouse = new Mouse();
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                light();
                blink.start();
            }

            @Override
            public void focusLost(FocusEvent e) {
                blink.stop();
                lit = false;
                repaint();
            }
        });
        enableInputMethods(true);
        addInputMethodListener(new Composing());
        show(first);
    }

    // ---- what's shown -----------------------------------------------------------------------

    void show(Editor now) {
        editor = now;
        pointer = new Pointer(now);
        composing = "";
        if (watched.add(now)) {
            now.onChange(() -> {
                if (editor == now) {
                    changed();
                }
            });
        }
        drawnCaret = now.caret();
        revalidate();
        repaint();
    }

    void forget(Set<Editor> open) {
        watched.retainAll(open);
    }

    private void changed() {
        Dimension size = getPreferredSize();
        if (!size.equals(getSize()) && getParent() != null) {
            revalidate();
        }
        light();
        if (editor.caret() != drawnCaret || !editor.selected()) {
            drawnCaret = editor.caret();
            reveal();
        }
        repaint();
    }

    /** Scrolls to the cursor. */
    void reveal() {
        if (getSize().height < getPreferredSize().height || getSize().width < getPreferredSize().width) {
            setSize(getPreferredSize());   // it's grown, and isn't laid out again yet
        }
        Box caret = stack().shown(editor.cursor());
        scrollRectToVisible(new Rectangle((int) caret.x() - 20, (int) caret.y() - 12, 40, (int) caret.height() + 24));
    }

    PageStack stack() {
        PageLayout layout = editor.layout();
        double room = getParent() == null ? getWidth() : getParent().getWidth();
        double scale = zoom == 0 ? PageStack.fitting(editor.doc().page(), room) : zoom / 100.0 * PageStack.FULL;
        return new PageStack(layout, scale, room);
    }

    int percent() {
        return (int) Math.round(stack().scale() / PageStack.FULL * 100);
    }

    boolean fits() {
        return zoom == 0;
    }

    /** @param now percent, or 0 for as large as fits */
    void zoom(int now) {
        zoom = now;
        revalidate();
        repaint();
        SwingUtilities.invokeLater(this::reveal);
    }

    private void light() {
        lit = isFocusOwner();
        if (blink.isRunning()) {
            blink.restart();
        }
    }

    private void blink() {
        lit = !lit;
        Box caret = stack().shown(editor.cursor());
        repaint((int) caret.x() - 2, (int) caret.y() - 2, 6, (int) caret.height() + 4);
    }

    // ---- drawing ----------------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        PageStack stack = stack();
        Rectangle clip = g.getClipBounds();
        Color back = UIManager.getColor("Panel.background");
        Color fore = UIManager.getColor("Panel.foreground");
        g.setColor(back == null || fore == null ? Color.LIGHT_GRAY : mixed(back, fore));
        g.fill(clip);
        int first = stack.page(clip.y);
        int last = stack.page(clip.y + clip.height);
        Rectangle seen = getVisibleRect();
        double fine = stack.scale() * g.getTransform().getScaleY();
        pictures.near(stack.layout().pictures(Math.max(0, stack.page(seen.y) - 1), stack.page(seen.y + seen.height) + 1), fine);
        for (int page = first; page <= last; page++) {
            Rectangle2D paper = new Rectangle2D.Double(stack.left(), stack.top(page), stack.pageWidth(), stack.pageHeight());
            g.setColor(new Color(0, 0, 0, 60));
            g.draw(paper);
            g.setColor(Color.WHITE);   // as it will print, whatever the theme
            g.fill(paper);
            Graphics2D on = (Graphics2D) g.create();
            on.clip(paper);
            on.translate(paper.getX(), paper.getY());
            on.scale(stack.scale(), stack.scale());
            double top = (clip.y - paper.getY()) / stack.scale();
            stack.layout().draw(page, top, top + clip.height / stack.scale(),
                    new SwingPen(on, (data, wide, high) -> pictures.at(data, wide * fine, high * fine)));
            if (editor.selected() && editor.picture().isEmpty()) {
                on.setColor(SELECTED);
                stack.layout().selected(page, editor.from(), editor.to()).forEach(box -> on.fill(shape(box)));
            }
            on.dispose();
        }
        pointer.picture(stack).ifPresent(box -> {
            g.setColor(HOLD);
            g.draw(shape(pointer.outline().orElse(box)));
            Pointer.corners(pointer.outline().orElse(box)).forEach(corner -> g.fill(shape(corner)));
        });
        caret(g, stack);
        g.dispose();
    }

    private void caret(Graphics2D g, PageStack stack) {
        if (editor.selected() && composing.isEmpty()) {
            return;
        }
        Box caret = stack.shown(editor.cursor());
        if (!composing.isEmpty()) {
            g.setFont(g.getFont().deriveFont((float) (caret.height() * 0.8)));
            int wide = g.getFontMetrics().stringWidth(composing);
            g.setColor(Color.WHITE);
            g.fill(new Rectangle2D.Double(caret.x(), caret.y(), wide + 2, caret.height()));
            g.setColor(Color.BLACK);
            g.drawString(composing, (float) caret.x(), (float) (caret.y() + caret.height() * 0.8));
            g.fill(new Rectangle2D.Double(caret.x(), caret.y() + caret.height() - 1, wide, 1));
        } else if (lit) {
            g.setColor(Color.BLACK);
            g.fill(new Rectangle2D.Double(caret.x() - 0.5, caret.y(), Math.max(1.2, caret.height() / 14), caret.height()));
        }
    }

    private static Rectangle2D shape(Box box) {
        return new Rectangle2D.Double(box.x(), box.y(), box.width(), box.height());
    }

    private static Color mixed(Color back, Color fore) {
        return new Color((back.getRed() * 9 + fore.getRed()) / 10, (back.getGreen() * 9 + fore.getGreen()) / 10, (back.getBlue() * 9 + fore.getBlue()) / 10);
    }

    // ---- the mouse --------------------------------------------------------------------------

    private final class Mouse extends MouseAdapter {

        @Override
        public void mousePressed(MouseEvent e) {
            requestFocusInWindow();
            if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger()) {
                pointer.menu(stack(), e.getX(), e.getY());
            } else if (SwingUtilities.isLeftMouseButton(e)) {
                pointer.press(stack(), e.getX(), e.getY(), e.getClickCount(), e.isShiftDown());
                repaint();
            }
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            if (SwingUtilities.isLeftMouseButton(e)) {
                pointer.drag(stack(), e.getX(), e.getY());
                scrollRectToVisible(new Rectangle(e.getX(), e.getY(), 1, 1));
                repaint();
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            if (SwingUtilities.isLeftMouseButton(e)) {
                pointer.release(stack());
                repaint();
            }
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            setCursor(Cursor.getPredefinedCursor(switch (pointer.shape(stack(), e.getX(), e.getY())) {
                case TEXT -> Cursor.TEXT_CURSOR;
                case ARROW -> Cursor.DEFAULT_CURSOR;
                case PICTURE -> Cursor.HAND_CURSOR;
                case UP_AND_RIGHT -> Cursor.NE_RESIZE_CURSOR;
                case DOWN_AND_RIGHT -> Cursor.SE_RESIZE_CURSOR;
            }));
        }
    }

    // ---- the keys ---------------------------------------------------------------------------

    private void keys() {
        int ctrl = Keys.shortcut();
        int word = MAC ? InputEvent.ALT_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
        move(KeyEvent.VK_LEFT, 0, Move.LEFT);
        move(KeyEvent.VK_RIGHT, 0, Move.RIGHT);
        move(KeyEvent.VK_UP, 0, Move.UP);
        move(KeyEvent.VK_DOWN, 0, Move.DOWN);
        move(KeyEvent.VK_LEFT, word, Move.WORD_LEFT);
        move(KeyEvent.VK_RIGHT, word, Move.WORD_RIGHT);
        move(KeyEvent.VK_HOME, 0, Move.LINE_START);
        move(KeyEvent.VK_END, 0, Move.LINE_END);
        move(KeyEvent.VK_HOME, ctrl, Move.START);
        move(KeyEvent.VK_END, ctrl, Move.END);
        move(KeyEvent.VK_PAGE_UP, 0, Move.SCREEN_UP);
        move(KeyEvent.VK_PAGE_DOWN, 0, Move.SCREEN_DOWN);
        if (MAC) {
            move(KeyEvent.VK_LEFT, ctrl, Move.LINE_START);
            move(KeyEvent.VK_RIGHT, ctrl, Move.LINE_END);
            move(KeyEvent.VK_UP, ctrl, Move.START);
            move(KeyEvent.VK_DOWN, ctrl, Move.END);
        }
        key(KeyEvent.VK_ENTER, 0, () -> editor.enter());
        key(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK, () -> editor.line());
        key(KeyEvent.VK_TAB, 0, () -> editor.tab(false));
        key(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK, () -> editor.tab(true));
        for (int shift : new int[] {0, InputEvent.SHIFT_DOWN_MASK}) {
            key(KeyEvent.VK_BACK_SPACE, shift, () -> editor.delete(false, false));
        }
        key(KeyEvent.VK_DELETE, 0, () -> editor.delete(true, false));
        key(KeyEvent.VK_BACK_SPACE, word, () -> editor.delete(false, true));
        key(KeyEvent.VK_DELETE, word, () -> editor.delete(true, true));
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                int held = e.getModifiersEx() & (InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK | InputEvent.ALT_DOWN_MASK);
                // AltGr, which types characters such as @ on many keyboards, comes as Ctrl and Alt. On a Mac, Option does.
                boolean types = held == 0 || held == (InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK) || MAC && held == InputEvent.ALT_DOWN_MASK;
                if (types && c != KeyEvent.CHAR_UNDEFINED && c >= ' ' && c != 0x7F) {
                    type(String.valueOf(c));
                    e.consume();
                }
            }
        });
    }

    /** Half of a character such as an emoji, until the other half comes. */
    private String half = "";

    private void type(String text) {
        String all = half + text;
        half = "";
        if (Character.isHighSurrogate(all.charAt(all.length() - 1))) {
            half = all.substring(all.length() - 1);
            all = all.substring(0, all.length() - 1);
        }
        editor.type(all);
    }

    private void key(int code, int held, Runnable run) {
        Keys.bind(this, WHEN_FOCUSED, KeyStroke.getKeyStroke(code, held), run);
    }

    private void move(int code, int held, Move move) {
        for (int shift : new int[] {0, InputEvent.SHIFT_DOWN_MASK}) {
            key(code, held | shift, () -> editor.move(move, shift != 0, getVisibleRect().height / stack().scale()));
        }
    }

    // ---- input methods ----------------------------------------------------------------------

    private final class Composing implements InputMethodListener {

        @Override
        public void inputMethodTextChanged(InputMethodEvent e) {
            StringBuilder done = new StringBuilder();
            StringBuilder still = new StringBuilder();
            AttributedCharacterIterator text = e.getText();
            if (text != null) {
                int committed = e.getCommittedCharacterCount();
                for (char c = text.first(); c != CharacterIterator.DONE; c = text.next()) {
                    (committed-- > 0 ? done : still).append(c);
                }
            }
            composing = still.toString();
            if (!done.isEmpty()) {
                type(done.toString());
            }
            e.consume();
            repaint();
        }

        @Override
        public void caretPositionChanged(InputMethodEvent e) {
            e.consume();
        }
    }

    @Override
    public InputMethodRequests getInputMethodRequests() {
        return new InputMethodRequests() {
            @Override
            public Rectangle getTextLocation(TextHitInfo offset) {
                Box caret = stack().shown(editor.cursor());
                Point on = isShowing() ? getLocationOnScreen() : new Point();
                return new Rectangle(on.x + (int) caret.x(), on.y + (int) caret.y(), 1, (int) caret.height());
            }

            @Override
            public TextHitInfo getLocationOffset(int x, int y) {
                return null;
            }

            @Override
            public int getInsertPositionOffset() {
                return editor.from();
            }

            @Override
            public AttributedCharacterIterator getCommittedText(int from, int to, AttributedCharacterIterator.Attribute[] attributes) {
                return new AttributedString(editor.doc().text(from, to)).getIterator();
            }

            @Override
            public int getCommittedTextLength() {
                return editor.doc().length();
            }

            @Override
            public AttributedCharacterIterator cancelLatestCommittedText(AttributedCharacterIterator.Attribute[] attributes) {
                return null;
            }

            @Override
            public AttributedCharacterIterator getSelectedText(AttributedCharacterIterator.Attribute[] attributes) {
                return new AttributedString(editor.copied().text()).getIterator();
            }
        };
    }

    // ---- scrolling --------------------------------------------------------------------------

    @Override
    public Dimension getPreferredSize() {
        PageStack stack = stack();
        return new Dimension((int) Math.ceil(Math.max(stack.width(), 1)), (int) Math.ceil(stack.height()));
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(700, 500);
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 40;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(40, visible.height - 40);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() != null && getParent().getWidth() >= getPreferredSize().width;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
    }

    // ---- for screen readers -----------------------------------------------------------------

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new Read();
            accessibleContext.setAccessibleName("Document");
        }
        return accessibleContext;
    }

    private final class Read extends AccessibleJComponent implements AccessibleText {

        private static final long serialVersionUID = 1L;
        private transient Doc read;
        private String text = "";

        private String text() {
            if (read != editor.doc()) {
                read = editor.doc();
                text = read.text();
            }
            return text;
        }

        @Override
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.TEXT;
        }

        @Override
        public AccessibleStateSet getAccessibleStateSet() {
            AccessibleStateSet states = super.getAccessibleStateSet();
            states.add(AccessibleState.EDITABLE);
            states.add(AccessibleState.MULTI_LINE);
            return states;
        }

        @Override
        public AccessibleText getAccessibleText() {
            return this;
        }

        @Override
        public int getIndexAtPoint(Point p) {
            PageStack.At at = stack().at(p.x, p.y);
            return stack().layout().at(at.page(), at.x(), at.y());
        }

        @Override
        public Rectangle getCharacterBounds(int i) {
            Box caret = stack().shown(stack().layout().caret(Math.clamp(i, 0, editor.doc().length())));
            return new Rectangle((int) caret.x(), (int) caret.y(), 1, (int) caret.height());
        }

        @Override
        public int getCharCount() {
            return editor.doc().length();
        }

        @Override
        public int getCaretPosition() {
            return editor.caret();
        }

        @Override
        public String getAtIndex(int part, int index) {
            return around(part, index, 0);
        }

        @Override
        public String getAfterIndex(int part, int index) {
            return around(part, index, 1);
        }

        @Override
        public String getBeforeIndex(int part, int index) {
            return around(part, index, -1);
        }

        private String around(int part, int index, int step) {
            String all = text();
            if (index < 0 || index >= all.length()) {
                return null;
            }
            java.text.BreakIterator parts = switch (part) {
                case WORD -> java.text.BreakIterator.getWordInstance();
                case SENTENCE -> java.text.BreakIterator.getSentenceInstance();
                default -> java.text.BreakIterator.getCharacterInstance();
            };
            parts.setText(all);
            int end = parts.following(index);
            int start = parts.previous();
            if (step > 0) {
                start = end;
                end = start >= all.length() ? java.text.BreakIterator.DONE : parts.following(start);
            } else if (step < 0) {
                end = start;
                start = start == 0 ? java.text.BreakIterator.DONE : parts.preceding(start);
            }
            return start == java.text.BreakIterator.DONE || end == java.text.BreakIterator.DONE ? null : all.substring(start, end);
        }

        @Override
        public AttributeSet getCharacterAttribute(int i) {
            return SimpleAttributeSet.EMPTY;
        }

        @Override
        public int getSelectionStart() {
            return editor.from();
        }

        @Override
        public int getSelectionEnd() {
            return editor.to();
        }

        @Override
        public String getSelectedText() {
            return editor.selected() ? editor.copied().text() : null;
        }
    }
}
