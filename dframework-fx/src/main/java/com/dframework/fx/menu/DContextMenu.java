package com.dframework.fx.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.skin.TextAreaSkin;
import javafx.scene.control.skin.TextFieldSkin;
import javafx.scene.image.ImageView;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Window;

import com.dframework.fx.FxIcons;
import com.dframework.fx.command.DCommandPalette;

/**
 * The right-click menu for a whole window: Copy, Cut and Paste for the place under the pointer, then the items
 * that panels add for that place, then Command palette and About.
 *
 * <p>Install it once, on the window:
 *
 * <pre>{@code
 * DContextMenu.install(stage, this::showAbout);
 * }</pre>
 *
 * <p>A right-click anywhere in the window, Shift+F10 or the keyboard's menu key opens it (JavaFX turns the keys
 * into the same request). The right-click first moves the keyboard focus to the place clicked, and in a text
 * box puts the caret there unless the click was in the selection.
 *
 * <p><b>Text boxes</b> have JavaFX's own menu (Undo, Redo, Cut, Copy, Paste, Delete, Select All). This menu takes
 * its place, so there is one menu, and keeps all of its editing items: Copy, Cut, Paste, Delete and Select all
 * first, then Undo and Redo, then Command palette and About.
 *
 * <p><b>A control with its own menu</b> ({@link Control#getContextMenu()}) keeps it: JavaFX shows that one, and
 * this menu adds Command palette and About to its end, once.
 *
 * <p><b>Items for the place under the pointer.</b> A panel, Cartridge or App Deck adds its own with
 * {@link #addItems(Node, Contributor)}. When the menu opens, it asks every node from the one under the pointer
 * out to the scene's root, nearest first, and shows each one's items as a group between separators.
 */
public final class DContextMenu {

    /** Names of the items, for tests and for finding them. */
    public static final String COPY = "Copy";
    public static final String CUT = "Cut";
    public static final String PASTE = "Paste";
    public static final String DELETE = "Delete";
    public static final String SELECT_ALL = "Select all";
    public static final String UNDO = "Undo";
    public static final String REDO = "Redo";
    public static final String COMMAND_PALETTE = "Command palette";
    public static final String ABOUT = "About DFramework";

    private static final Object KEY = DContextMenu.class;
    private static final Object CONTRIBUTORS_KEY = DContextMenu.class.getName() + ".contributors";
    private static final Object ADDED_KEY = DContextMenu.class.getName() + ".added";

    /** Items for the place under the pointer: {@code target} is the node there. Return an empty list for none. */
    @FunctionalInterface
    public interface Contributor {
        List<? extends MenuItem> items(Node target);
    }

    private final Runnable about;
    private String aboutText = ABOUT;
    private final List<Contributor> windowItems = new ArrayList<>();
    private ContextMenu showing;

    private DContextMenu(Window window, Runnable about) {
        this.about = about;
        window.addEventFilter(MouseEvent.MOUSE_PRESSED, this::pressed);
        window.addEventFilter(ContextMenuEvent.CONTEXT_MENU_REQUESTED, this::requested);
    }

    /** Installs the menu on {@code window}. {@code about} opens the app's own About box, or is null for none. */
    public static DContextMenu install(Window window, Runnable about) {
        Objects.requireNonNull(window, "window");
        if (window.getProperties().get(KEY) instanceof DContextMenu existing) {
            return existing;
        }
        DContextMenu menu = new DContextMenu(window, about);
        window.getProperties().put(KEY, menu);
        return menu;
    }

    /** The menu installed on the window showing {@code node}, if any. */
    public static Optional<DContextMenu> of(Node node) {
        Scene scene = node.getScene();
        Window w = scene == null ? null : scene.getWindow();
        return w != null && w.getProperties().get(KEY) instanceof DContextMenu m ? Optional.of(m) : Optional.empty();
    }

    /**
     * Adds items to the menu whenever it opens over {@code owner} or anything inside it. They go above Command
     * palette and About; an inner node's come before an outer one's.
     */
    public static void addItems(Node owner, Contributor contributor) {
        Objects.requireNonNull(contributor, "contributor");
        contributors(owner).add(contributor);
    }

    /** Takes back items added with {@link #addItems(Node, Contributor)}. */
    public static void removeItems(Node owner, Contributor contributor) {
        contributors(owner).remove(contributor);
    }

    @SuppressWarnings("unchecked")
    private static List<Contributor> contributors(Node owner) {
        return (List<Contributor>) owner.getProperties().computeIfAbsent(CONTRIBUTORS_KEY, k -> new ArrayList<Contributor>());
    }

    /** Adds items for the whole window, after any the nodes under the pointer add. */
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
    public Optional<ContextMenu> showing() {
        return showing != null && showing.isShowing() ? Optional.of(showing) : Optional.empty();
    }

    /** The last menu this opened: for tests. */
    ContextMenu lastMenu() {
        return showing;
    }

    // ---- opening ---------------------------------------------------------------------------------

    /** A right-click press: the focus, and in a text box the caret, go to the place clicked. */
    private void pressed(MouseEvent e) {
        if (e.getButton() == MouseButton.SECONDARY && e.getTarget() instanceof Node node) {
            focus(node, e.getX(), e.getY(), e.getSceneX(), e.getSceneY());
        }
    }

    /** The request for a menu, from the mouse or the keyboard. */
    private void requested(ContextMenuEvent e) {
        if (!(e.getTarget() instanceof Node node)) {
            return;
        }
        Node target = node;
        Control owning = owningControl(target);
        // A control given its own menu, or a node that handles the request itself, keeps it: JavaFX shows that
        // one, with Command palette and About added to its end. A text box's built-in menu is replaced, below.
        for (Node n = target; n != null; n = n.getParent()) {
            if (n instanceof Control c && c.getContextMenu() != null) {
                addOurItems(c.getContextMenu(), c);
                return;
            }
            if (n.getOnContextMenuRequested() != null || n instanceof TextInputControl) {
                if (n.getOnContextMenuRequested() != null) {
                    return;
                }
                break;
            }
        }
        e.consume();   // instead of a text box's built-in menu, never as well as it
        if (showing != null) {
            showing.hide();
        }
        ContextMenu menu = menuFor(owning instanceof TextInputControl t ? t : target);
        showing = menu;
        // Anchored to the scene's root, not the node: a menu takes its styles from its anchor, and a focused
        // text box's highlight would colour the whole menu.
        Node anchor = target.getScene() != null ? target.getScene().getRoot() : target;
        if (e.isKeyboardTrigger() || e.getScreenX() == 0 && e.getScreenY() == 0) {
            Bounds b = target.localToScreen(target.getBoundsInLocal());
            if (b != null) {
                menu.show(anchor, b.getMinX() + Math.min(16, b.getWidth() / 2), b.getMaxY());
            }
        } else {
            menu.show(anchor, e.getScreenX(), e.getScreenY());
        }
    }

    /** The nearest control at or around {@code node}: a text box's inner text node belongs to the text box. */
    private static Control owningControl(Node node) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n instanceof Control c) {
                return c;
            }
        }
        return null;
    }

    /** Moves the focus to the place clicked; in a text box, the caret too, unless the click is in the selection. */
    static void focus(Node node, double x, double y, double sceneX, double sceneY) {
        Control owning = owningControl(node);
        Node target = owning != null ? owning : node;
        if (target.isFocusTraversable() && !target.isDisabled()) {
            target.requestFocus();
        }
        if (owning instanceof TextInputControl text) {
            Point2D local = text.sceneToLocal(sceneX, sceneY);
            int at = -1;
            if (text.getSkin() instanceof TextFieldSkin skin) {
                at = skin.getIndex(local.getX(), local.getY()).getInsertionIndex();
            } else if (text.getSkin() instanceof TextAreaSkin skin) {
                at = skin.getIndex(local.getX(), local.getY()).getInsertionIndex();
            }
            int start = text.getSelection().getStart();
            int end = text.getSelection().getEnd();
            if (at >= 0 && (start == end || at < start || at > end)) {
                text.positionCaret(Math.min(at, text.getLength()));
            }
        }
    }

    // ---- building --------------------------------------------------------------------------------

    /**
     * The menu for {@code target}, without showing it: the editing items, the items added for that place, then
     * Command palette and About.
     */
    public ContextMenu menuFor(Node target) {
        ContextMenu menu = new ContextMenu();
        menu.setId("DContextMenu");
        Control owning = owningControl(target);
        TextInputControl text = owning instanceof TextInputControl t ? t : null;
        menu.getItems().addAll(editingItems(text));
        if (text != null) {
            menu.getItems().add(new SeparatorMenuItem());
            menu.getItems().addAll(undoItems(text));
        }
        for (List<? extends MenuItem> group : contributed(target)) {
            menu.getItems().add(new SeparatorMenuItem());
            menu.getItems().addAll(group);
        }
        menu.getItems().add(new SeparatorMenuItem());
        menu.getItems().addAll(appItems(target));
        return menu;
    }

    private List<List<? extends MenuItem>> contributed(Node target) {
        List<List<? extends MenuItem>> groups = new ArrayList<>();
        for (Node n = target; n != null; n = n.getParent()) {
            if (n.getProperties().get(CONTRIBUTORS_KEY) instanceof List<?> list) {
                for (Object o : List.copyOf(list)) {
                    addGroup(groups, ((Contributor) o).items(target));
                }
            }
        }
        for (Contributor contributor : windowItems) {
            addGroup(groups, contributor.items(target));
        }
        return groups;
    }

    private static void addGroup(List<List<? extends MenuItem>> groups, List<? extends MenuItem> items) {
        if (items != null && !items.isEmpty()) {
            groups.add(items);
        }
    }

    /** Copy, Cut, Paste, Delete and Select all: always there, and disabled where they can't be used. */
    static List<MenuItem> editingItems(TextInputControl text) {
        boolean editable = text != null && text.isEditable() && !text.isDisabled();
        boolean selected = text != null && text.getSelection().getLength() > 0;
        boolean secret = text instanceof PasswordField;
        List<MenuItem> items = new ArrayList<>();
        items.add(item(COPY, "copy", selected && !secret, () -> text.copy()));
        items.add(item(CUT, null, editable && selected && !secret, () -> text.cut()));
        items.add(item(PASTE, "paste", editable, () -> text.paste()));
        if (text != null) {
            items.add(item(DELETE, "delete", editable && selected, () -> text.deleteText(text.getSelection())));
        }
        items.add(item(SELECT_ALL, null, text != null && !text.isDisabled() && text.getLength() > 0,
                () -> {
                    text.requestFocus();
                    text.selectAll();
                }));
        return items;
    }

    private static List<MenuItem> undoItems(TextInputControl text) {
        boolean editable = text.isEditable() && !text.isDisabled();
        return List.of(
                item(UNDO, null, editable && text.isUndoable(), text::undo),
                item(REDO, null, editable && text.isRedoable(), text::redo));
    }

    private List<MenuItem> appItems(Node target) {
        Optional<DCommandPalette> palette = DCommandPalette.of(target);
        // Both open something that takes the focus: wait until the menu has closed and handed the focus back.
        MenuItem commands = item(COMMAND_PALETTE, "command-palette", palette.isPresent(),
                () -> Platform.runLater(() -> palette.ifPresent(DCommandPalette::open)));
        MenuItem aboutItem = item(aboutText, "about", about != null, () -> Platform.runLater(about));
        return List.of(commands, aboutItem);
    }

    /** Adds Command palette and About to the end of a control's own menu, once. */
    private void addOurItems(ContextMenu own, Node target) {
        if (own.getProperties().containsKey(ADDED_KEY)) {
            return;
        }
        own.getProperties().put(ADDED_KEY, Boolean.TRUE);
        own.getItems().add(new SeparatorMenuItem());
        own.getItems().addAll(appItems(target));
    }

    /**
     * No accelerators: JavaFX would install them into the scene while the menu is open, where they'd act on the
     * box the menu was opened for. The keys work as they always do, without the menu.
     */
    private static MenuItem item(String name, String icon, boolean enabled, Runnable run) {
        MenuItem item = new MenuItem(name);
        item.setId(name);
        if (icon != null) {
            FxIcons.small(icon, 16).ifPresent(image -> item.setGraphic(new ImageView(image)));
        }
        item.setDisable(!enabled);
        item.setOnAction(e -> run.run());
        return item;
    }
}
