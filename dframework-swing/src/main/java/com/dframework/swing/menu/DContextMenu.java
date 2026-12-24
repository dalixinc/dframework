package com.dframework.swing.menu;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

import com.dframework.swing.command.DCommandPalette;
import com.dframework.swing.util.SwingIcons;

/**
 * The right-click menu for a whole window: Copy, Cut and Paste for the place under the pointer, then the items
 * that panels add for that place, then Command palette and About.
 *
 * <p>Install it once, on the window:
 *
 * <pre>{@code
 * DContextMenu.install(frame, () -> showAbout(frame));
 * }</pre>
 *
 * <p>A right-click anywhere in the window, Shift+F10 or the keyboard's menu key opens it. The right-click first
 * moves the keyboard focus to the place clicked, and in a text box puts the caret there unless the click was in
 * the selection, so Copy, Cut and Paste act where the user expects.
 *
 * <p>Copy, Cut and Paste use the component's own {@link TransferHandler}, the same as Ctrl+C, Ctrl+X and
 * Ctrl+V. They are always shown, and disabled where they can't be used: Cut and Paste only where the text can be
 * edited, Copy only where something is selected. Tables, lists and trees can Copy their selected rows.
 *
 * <p><b>Items for the place under the pointer.</b> A panel, Cartridge or App Deck adds its own with
 * {@link #addItems(JComponent, Contributor)}. When the menu opens, it asks every component from the one under
 * the pointer out to the window, nearest first, and shows each one's items as a group between separators. The
 * menu itself never changes for this.
 *
 * <p><b>A component with its own menu</b> ({@link JComponent#getComponentPopupMenu()}) keeps it: Swing shows
 * that one, and this menu adds Command palette and About to its end, once. There is never a second menu.
 */
public final class DContextMenu {

    /** Shift+F10, which opens the menu for the focused component, as on Windows and in most desktops. */
    public static final KeyStroke SHIFT_F10 = KeyStroke.getKeyStroke(KeyEvent.VK_F10, InputEvent.SHIFT_DOWN_MASK);

    /** The keyboard's own menu key. */
    public static final KeyStroke MENU_KEY = KeyStroke.getKeyStroke(KeyEvent.VK_CONTEXT_MENU, 0);

    /** Names of the items, for tests and for finding them. */
    public static final String COPY = "Copy";
    public static final String CUT = "Cut";
    public static final String PASTE = "Paste";
    public static final String SELECT_ALL = "Select all";
    public static final String COMMAND_PALETTE = "Command palette";
    public static final String ABOUT = "About DFramework";

    private static final String CLIENT_KEY = DContextMenu.class.getName();
    private static final String CONTRIBUTORS_KEY = DContextMenu.class.getName() + ".contributors";
    private static final String ADDED_KEY = DContextMenu.class.getName() + ".added";
    private static final String OPEN_ACTION = "dframework.contextMenu.open";
    private static boolean listening;

    /**
     * Items for the place under the pointer. {@code target} is the deepest component there; {@code point} is in
     * its coordinates (for the keyboard, a point inside it). Return an empty list to add nothing.
     */
    @FunctionalInterface
    public interface Contributor {
        List<? extends JMenuItem> items(Component target, Point point);
    }

    private final JRootPane root;
    private final Runnable about;
    private String aboutText = ABOUT;
    private final List<Contributor> windowItems = new ArrayList<>();
    private JPopupMenu showing;

    private DContextMenu(JRootPane root, Runnable about) {
        this.root = root;
        this.about = about;
    }

    /** Installs the menu on {@code window}. {@code about} opens the app's own About box, or is null for none. */
    public static DContextMenu install(RootPaneContainer window, Runnable about) {
        return install(window.getRootPane(), about);
    }

    /** Installs the menu on the window owning {@code root}, or returns the one already there. */
    public static DContextMenu install(JRootPane root, Runnable about) {
        Objects.requireNonNull(root, "root");
        if (root.getClientProperty(CLIENT_KEY) instanceof DContextMenu existing) {
            return existing;
        }
        DContextMenu menu = new DContextMenu(root, about);
        root.putClientProperty(CLIENT_KEY, menu);
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(SHIFT_F10, OPEN_ACTION);
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(MENU_KEY, OPEN_ACTION);
        root.getActionMap().put(OPEN_ACTION, new AbstractAction() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                menu.openForFocus();
            }
        });
        listen();
        return menu;
    }

    /** The menu installed on {@code component}'s window, if any. */
    public static Optional<DContextMenu> of(Component component) {
        JRootPane r = component instanceof RootPaneContainer c ? c.getRootPane() : SwingUtilities.getRootPane(component);
        return r != null && r.getClientProperty(CLIENT_KEY) instanceof DContextMenu m ? Optional.of(m) : Optional.empty();
    }

    /**
     * Adds items to the menu whenever it opens over {@code owner} or anything inside it. They go above Command
     * palette and About; an inner component's come before an outer one's.
     */
    public static void addItems(JComponent owner, Contributor contributor) {
        Objects.requireNonNull(contributor, "contributor");
        contributors(owner).add(contributor);
    }

    /** Takes back items added with {@link #addItems(JComponent, Contributor)}. */
    public static void removeItems(JComponent owner, Contributor contributor) {
        contributors(owner).remove(contributor);
    }

    @SuppressWarnings("unchecked")
    private static List<Contributor> contributors(JComponent owner) {
        Object list = owner.getClientProperty(CONTRIBUTORS_KEY);
        if (list instanceof List<?> l) {
            return (List<Contributor>) l;
        }
        List<Contributor> created = new ArrayList<>();
        owner.putClientProperty(CONTRIBUTORS_KEY, created);
        return created;
    }

    /** Adds items for the whole window, after any the components under the pointer add. */
    public DContextMenu addItems(Contributor contributor) {
        windowItems.add(Objects.requireNonNull(contributor, "contributor"));
        return this;
    }

    /** Names the About item, for an app whose About box has its own name, such as an App Deck's "About Disk Doctor". */
    public DContextMenu setAboutText(String text) {
        aboutText = Objects.requireNonNull(text, "text");
        return this;
    }

    /** The menu now open, if any. */
    public Optional<JPopupMenu> showing() {
        return showing != null && showing.isVisible() ? Optional.of(showing) : Optional.empty();
    }

    /** The last menu this opened, shown or not (without a screen, it's built but can't be shown): for tests. */
    JPopupMenu lastMenu() {
        return showing;
    }

    // ---- opening ---------------------------------------------------------------------------------

    /** One listener for every window, so a right-click reaches the menu wherever it lands, even on a label. */
    private static synchronized void listen() {
        if (listening) {
            return;
        }
        listening = true;
        Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
            if (e instanceof MouseEvent m && m.isPopupTrigger() && !m.isConsumed()
                    && (m.getID() == MouseEvent.MOUSE_PRESSED || m.getID() == MouseEvent.MOUSE_RELEASED)) {
                of(m.getComponent()).ifPresent(menu -> menu.rightClicked(m));
            }
        }, AWTEvent.MOUSE_EVENT_MASK);
    }

    /** A right-click: focus and caret first, then the component's own menu, or this one. */
    void rightClicked(MouseEvent e) {
        Point inRoot = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), root);
        Component target = deepest(inRoot);
        if (SwingUtilities.getAncestorOfClass(JPopupMenu.class, target) != null) {
            return;   // a right-click on a menu that's already open
        }
        Point point = SwingUtilities.convertPoint(root, inRoot, target);
        if (e.getID() == MouseEvent.MOUSE_PRESSED || !(target.hasFocus())) {
            focus(target, point);
        }
        if (target instanceof JComponent c && c.getComponentPopupMenu() != null) {
            addOurItems(c.getComponentPopupMenu());   // Swing shows its own; one menu, with ours at the end
            return;
        }
        if (showing != null && showing.isVisible()) {
            return;   // pressed and released both say "popup trigger" on some systems: open once
        }
        JPopupMenu menu = menuFor(target, point);
        showing = menu;
        if (target.isShowing()) {
            menu.show(target, point.x, point.y);
        }
        e.consume();
    }

    /** Shift+F10 or the menu key: the menu for the focused component, at the caret in a text box. */
    void openForFocus() {
        Component target = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getPermanentFocusOwner();
        if (target == null || SwingUtilities.getRootPane(target) != root) {
            target = root.getContentPane();
        }
        Point point = new Point(Math.min(16, target.getWidth() / 2), target.getHeight() / 2);
        if (target instanceof JTextComponent text) {
            try {
                Rectangle2D caret = text.modelToView2D(text.getCaretPosition());
                if (caret != null) {
                    point = new Point((int) caret.getX(), (int) caret.getMaxY());
                }
            } catch (BadLocationException ignored) {
                // keep the middle of the box
            }
        }
        if (target instanceof JComponent c && c.getComponentPopupMenu() != null) {
            addOurItems(c.getComponentPopupMenu());
            if (target.isShowing()) {
                c.getComponentPopupMenu().show(target, point.x, point.y);
            }
            return;
        }
        JPopupMenu menu = menuFor(target, point);
        showing = menu;
        if (target.isShowing()) {
            menu.show(target, point.x, point.y);
        }
    }

    private Component deepest(Point inRoot) {
        Component c = SwingUtilities.getDeepestComponentAt(root, inRoot.x, inRoot.y);
        return c != null ? c : root.getContentPane();
    }

    /** Moves the focus to the place clicked; in a text box, the caret too, unless the click is in the selection. */
    static void focus(Component target, Point point) {
        if (target.isFocusable() && target.isEnabled()) {
            target.requestFocusInWindow();
        }
        if (target instanceof JTextComponent text) {
            int at = text.viewToModel2D(point);
            int start = text.getSelectionStart();
            int end = text.getSelectionEnd();
            if (at >= 0 && (start == end || at < start || at > end)) {
                text.setCaretPosition(at);
            }
        } else if (target instanceof JTable table) {
            int row = table.rowAtPoint(point);
            if (row >= 0 && !table.isRowSelected(row)) {
                table.setRowSelectionInterval(row, row);
            }
        } else if (target instanceof JList<?> list) {
            int index = list.locationToIndex(point);
            Rectangle cell = index >= 0 ? list.getCellBounds(index, index) : null;
            if (cell != null && cell.contains(point) && !list.isSelectedIndex(index)) {
                list.setSelectedIndex(index);
            }
        }
    }

    // ---- building --------------------------------------------------------------------------------

    /**
     * The menu for {@code target} at {@code point}, without showing it: the editing items, the items added for
     * that place, then Command palette and About.
     */
    public JPopupMenu menuFor(Component target, Point point) {
        JPopupMenu menu = new JPopupMenu();
        menu.setName("DContextMenu");
        editingItems(target).forEach(menu::add);
        for (List<? extends JMenuItem> group : contributed(target, point)) {
            menu.addSeparator();
            group.forEach(menu::add);
        }
        menu.addSeparator();
        appItems(target).forEach(menu::add);
        return menu;
    }

    /** Each contributor's items, nearest component first, then the window's own; empty groups left out. */
    private List<List<? extends JMenuItem>> contributed(Component target, Point point) {
        List<List<? extends JMenuItem>> groups = new ArrayList<>();
        for (Component c = target; c != null && c != root.getParent(); c = c.getParent()) {
            if (c instanceof JComponent j && j.getClientProperty(CONTRIBUTORS_KEY) instanceof List<?> list) {
                for (Object o : List.copyOf(list)) {
                    addGroup(groups, ((Contributor) o).items(target, point));
                }
            }
        }
        for (Contributor contributor : windowItems) {
            addGroup(groups, contributor.items(target, point));
        }
        return groups;
    }

    private static void addGroup(List<List<? extends JMenuItem>> groups, List<? extends JMenuItem> items) {
        if (items != null && !items.isEmpty()) {
            groups.add(items);
        }
    }

    /** Copy, Cut, Paste and Select all, always there, and disabled where they can't be used. */
    static List<JMenuItem> editingItems(Component target) {
        JTextComponent text = target instanceof JTextComponent t ? t : null;
        JComponent rows = target instanceof JTable || target instanceof JList<?> || target instanceof JTree
                ? (JComponent) target : null;
        boolean editable = text != null && text.isEditable() && text.isEnabled();
        boolean selected = text != null && text.getSelectionStart() != text.getSelectionEnd();
        boolean secret = text instanceof JPasswordField;

        boolean canCopy = text != null ? selected && !secret
                : rows != null && rows.getTransferHandler() != null && hasSelection(rows);
        JComponent source = text != null ? text : rows;
        List<JMenuItem> items = new ArrayList<>();
        items.add(item(COPY, "copy", ctrl(KeyEvent.VK_C), canCopy, () -> transfer(TransferHandler.getCopyAction(), source)));
        items.add(item(CUT, null, ctrl(KeyEvent.VK_X), editable && selected && !secret,
                () -> transfer(TransferHandler.getCutAction(), source)));
        items.add(item(PASTE, "paste", ctrl(KeyEvent.VK_V), editable,
                () -> transfer(TransferHandler.getPasteAction(), source)));
        items.add(item(SELECT_ALL, null, ctrl(KeyEvent.VK_A), text != null && text.isEnabled()
                && text.getDocument().getLength() > 0, () -> {
                    text.requestFocusInWindow();
                    text.selectAll();
                }));
        return items;
    }

    private static boolean hasSelection(JComponent rows) {
        return rows instanceof JTable t ? t.getSelectedRowCount() > 0
                : rows instanceof JList<?> l ? !l.isSelectionEmpty()
                : rows instanceof JTree tr && tr.getSelectionCount() > 0;
    }

    /** Runs a TransferHandler action as Ctrl+C, Ctrl+X or Ctrl+V would, on {@code source}. */
    private static void transfer(Action action, JComponent source) {
        if (source != null) {
            source.requestFocusInWindow();
            action.actionPerformed(new ActionEvent(source, ActionEvent.ACTION_PERFORMED, (String) action.getValue(Action.NAME)));
        }
    }

    /** Command palette and About, for this window. */
    private List<JMenuItem> appItems(Component target) {
        Optional<DCommandPalette> palette = DCommandPalette.of(root);
        // Both open something that takes the focus: wait until the menu has closed and handed the focus back.
        JMenuItem commands = item(COMMAND_PALETTE, "command-palette",
                palette.map(DCommandPalette::getKeyStroke).orElse(null), palette.isPresent(),
                () -> SwingUtilities.invokeLater(() -> palette.ifPresent(DCommandPalette::open)));
        JMenuItem aboutItem = item(aboutText, "about", null, about != null, () -> SwingUtilities.invokeLater(about));
        return List.of(commands, aboutItem);
    }

    /** Adds Command palette and About to the end of a component's own menu, once. */
    private void addOurItems(JPopupMenu own) {
        if (own.getClientProperty(ADDED_KEY) != null) {
            return;
        }
        own.putClientProperty(ADDED_KEY, Boolean.TRUE);
        own.addSeparator();
        appItems(own.getInvoker() != null ? own.getInvoker() : root).forEach(own::add);
    }

    private static KeyStroke ctrl(int key) {
        return KeyStroke.getKeyStroke(key, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
    }

    private static JMenuItem item(String name, String icon, KeyStroke shown, boolean enabled, Runnable run) {
        JMenuItem item = new JMenuItem(name);
        item.setName(name);
        if (icon != null) {
            SwingIcons.small(icon, 16).ifPresent(item::setIcon);
        }
        if (shown != null) {
            item.setAccelerator(shown);   // shown beside the item; a popup's items don't bind keys
        }
        item.setEnabled(enabled);
        item.addActionListener(e -> run.run());
        return item;
    }

}
