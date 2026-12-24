package com.dframework.swing.menu;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dframework.swing.command.DCommandPalette;

/** Uses a bare JRootPane (no window), so runs headless: the menus are built and checked, not shown. */
class DContextMenuTest {

    private final JRootPane root = new JRootPane();
    private final JTextField field = new JTextField("hello world", 20);
    private final JTextArea readOnly = new JTextArea("read only text");
    private final JLabel label = new JLabel("A label");
    private final JPanel panel = new JPanel(new BorderLayout());
    private final List<String> ran = new ArrayList<>();
    private DCommandPalette palette;
    private DContextMenu menu;

    @BeforeEach
    void setUp() throws Exception {
        onEdt(() -> {
            readOnly.setEditable(false);
            panel.add(field, BorderLayout.NORTH);
            panel.add(readOnly, BorderLayout.CENTER);
            panel.add(label, BorderLayout.SOUTH);
            root.setContentPane(panel);
            root.setSize(600, 400);
            root.getLayeredPane().setSize(600, 400);
            root.validate();
            panel.setBounds(0, 0, 600, 400);
            panel.doLayout();
            palette = DCommandPalette.install(root, DCommandPalette.DEFAULT_KEY_STROKE);
            menu = DContextMenu.install(root, () -> ran.add("about"));
            return null;
        });
    }

    private static List<String> names(JPopupMenu popup) {
        return Arrays.stream(popup.getComponents())
                .map(c -> c instanceof JMenuItem i ? i.getText() : "—")
                .toList();
    }

    private static JMenuItem item(JPopupMenu popup, String name) {
        return Arrays.stream(popup.getComponents())
                .filter(c -> c instanceof JMenuItem i && name.equals(i.getText()))
                .map(JMenuItem.class::cast).findFirst().orElseThrow();
    }

    @Test
    void hasCopyCutPasteThenCommandPaletteAndAbout() throws Exception {
        JPopupMenu popup = onEdt(() -> menu.menuFor(label, new Point(1, 1)));
        assertThat(names(popup)).containsExactly("Copy", "Cut", "Paste", "Select all", "—",
                "Command palette", "About DFramework");
    }

    @Test
    void copyCutAndPasteWorkInAnEditableBox() throws Exception {
        onEdt(() -> {
            field.select(0, 5);   // "hello"
            JPopupMenu popup = menu.menuFor(field, new Point(1, 1));
            assertThat(item(popup, "Copy").isEnabled()).isTrue();
            assertThat(item(popup, "Cut").isEnabled()).isTrue();
            assertThat(item(popup, "Paste").isEnabled()).isTrue();
            item(popup, "Cut").doClick(0);
            assertThat(field.getText()).isEqualTo(" world");

            field.setCaretPosition(field.getText().length());
            item(menu.menuFor(field, new Point(1, 1)), "Paste").doClick(0);
            assertThat(field.getText()).isEqualTo(" worldhello");

            field.select(1, 6);   // "world"
            item(menu.menuFor(field, new Point(1, 1)), "Copy").doClick(0);
            field.setCaretPosition(0);
            item(menu.menuFor(field, new Point(1, 1)), "Paste").doClick(0);
            assertThat(field.getText()).isEqualTo("world worldhello");

            item(menu.menuFor(field, new Point(1, 1)), "Select all").doClick(0);
            assertThat(field.getSelectedText()).isEqualTo("world worldhello");
            return null;
        });
    }

    @Test
    void cutAndPasteAreOffWhereTheTextCantBeEdited() throws Exception {
        onEdt(() -> {
            readOnly.select(0, 4);
            JPopupMenu popup = menu.menuFor(readOnly, new Point(1, 1));
            assertThat(item(popup, "Copy").isEnabled()).isTrue();
            assertThat(item(popup, "Cut").isEnabled()).isFalse();
            assertThat(item(popup, "Paste").isEnabled()).isFalse();

            JPopupMenu onLabel = menu.menuFor(label, new Point(1, 1));
            for (String name : List.of("Copy", "Cut", "Paste", "Select all")) {
                assertThat(item(onLabel, name).isEnabled()).as(name).isFalse();
            }
            field.select(0, 0);
            JPopupMenu nothingSelected = menu.menuFor(field, new Point(1, 1));
            assertThat(item(nothingSelected, "Copy").isEnabled()).isFalse();
            assertThat(item(nothingSelected, "Cut").isEnabled()).isFalse();
            assertThat(item(nothingSelected, "Paste").isEnabled()).isTrue();
            return null;
        });
    }

    @Test
    void aboutOpensTheAppsOwnAboutBox() throws Exception {
        onEdt(() -> {
            item(menu.menuFor(label, new Point(1, 1)), "About DFramework").doClick(0);
            return null;
        });
        onEdt(() -> null);   // it waits for the menu to close
        assertThat(ran).containsExactly("about");
    }

    @Test
    void commandPaletteOpensTheWindowsPalette() throws Exception {
        onEdt(() -> {
            assertThat(palette.isOpen()).isFalse();
            item(menu.menuFor(label, new Point(1, 1)), "Command palette").doClick(0);
            return null;
        });
        assertThat(onEdt(palette::isOpen)).isTrue();   // once the menu has closed
        onEdt(() -> {
            palette.close();
            return null;
        });
    }

    @Test
    void aRightClickBuildsTheMenuForThePlaceUnderThePointerAndMovesTheCaret() throws Exception {
        onEdt(() -> {
            field.setCaretPosition(0);
            Point inField = new Point(field.getWidth() - 2, field.getHeight() / 2);
            rightClick(field, inField);
            assertThat(menu.lastMenu()).isNotNull();
            assertThat(names(menu.lastMenu())).startsWith("Copy", "Cut", "Paste");
            assertThat(field.getCaretPosition()).isEqualTo(field.getText().length());   // the caret went to the click
            return null;
        });
    }

    @Test
    void aRightClickInTheSelectionKeepsIt() throws Exception {
        onEdt(() -> {
            field.select(0, field.getText().length());
            rightClick(field, new Point(4, field.getHeight() / 2));
            assertThat(field.getSelectedText()).isEqualTo("hello world");
            assertThat(item(menu.lastMenu(), "Copy").isEnabled()).isTrue();
            return null;
        });
    }

    @Test
    void aBoxWithItsOwnMenuKeepsItAndGetsOursAddedOnce() throws Exception {
        onEdt(() -> {
            JPopupMenu own = new JPopupMenu();
            own.add(new JMenuItem("Its own item"));
            field.setComponentPopupMenu(own);
            // Straight to the menu: sent through AWT, Swing itself would try to show the box's own menu, which
            // needs a screen.
            menu.rightClicked(trigger(field, new Point(2, 2)));
            menu.rightClicked(trigger(field, new Point(2, 2)));
            assertThat(menu.lastMenu()).isNull();   // no second menu of ours
            assertThat(names(own)).containsExactly("Its own item", "—", "Command palette", "About DFramework");
            return null;
        });
    }

    @Test
    void panelsAddTheirOwnItemsNearestFirst() throws Exception {
        onEdt(() -> {
            DContextMenu.addItems(panel, (target, point) -> List.of(new JMenuItem("Panel item")));
            DContextMenu.addItems(label, (target, point) -> List.of(new JMenuItem("Label item for " + ((JLabel) target).getText())));
            DContextMenu.addItems(field, (target, point) -> List.of());   // adds nothing, and no empty group
            menu.addItems((target, point) -> List.of(new JMenuItem("Window item")));

            assertThat(names(menu.menuFor(label, new Point(1, 1)))).containsExactly("Copy", "Cut", "Paste",
                    "Select all", "—", "Label item for A label", "—", "Panel item", "—", "Window item", "—",
                    "Command palette", "About DFramework");
            assertThat(names(menu.menuFor(field, new Point(1, 1)))).containsExactly("Copy", "Cut", "Paste",
                    "Select all", "—", "Panel item", "—", "Window item", "—", "Command palette", "About DFramework");
            return null;
        });
    }

    @Test
    void installingTwiceGivesTheSameMenuAndBindsTheKeys() throws Exception {
        assertThat(onEdt(() -> DContextMenu.install(root, null))).isSameAs(menu);
        assertThat(DContextMenu.of(field)).containsSame(menu);
        assertThat(root.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(DContextMenu.SHIFT_F10))
                .isNotNull();
        assertThat(root.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(DContextMenu.MENU_KEY))
                .isNotNull();
    }

    /** A right mouse press that the system calls a popup trigger, sent through AWT as a real one would be. */
    private static void rightClick(Component c, Point p) {
        c.dispatchEvent(trigger(c, p));
    }

    private static MouseEvent trigger(Component c, Point p) {
        return new MouseEvent(c, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, p.x, p.y, 1, true,
                MouseEvent.BUTTON3);
    }

    private static <T> T onEdt(Supplier<T> supplier) throws Exception {
        List<T> result = new ArrayList<>(1);
        SwingUtilities.invokeAndWait(() -> result.add(supplier.get()));
        return result.get(0);
    }
}
