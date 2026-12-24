package com.dframework.fx.menu;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;
import com.dframework.fx.command.DCommandPalette;

/** Needs JavaFX, and skips itself where JavaFX can't start. */
class DContextMenuTest {

    private final List<String> ran = new ArrayList<>();
    private Stage stage;
    private TextField field;
    private TextArea readOnly;
    private Label label;
    private VBox box;
    private DCommandPalette palette;
    private DContextMenu menu;

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @BeforeEach
    void setUp() throws Exception {
        onFx(() -> {
            field = new TextField("hello world");
            readOnly = new TextArea("read only text");
            readOnly.setEditable(false);
            label = new Label("A label");
            box = new VBox(field, readOnly, label);
            stage = new Stage();
            stage.setScene(new Scene(box, 400, 300));
            stage.show();
            palette = DCommandPalette.install(stage);
            menu = DContextMenu.install(stage, () -> ran.add("about"));
        });
    }

    @AfterEach
    void tearDown() throws Exception {
        onFx(() -> {
            menu.showing().ifPresent(ContextMenu::hide);
            palette.close();
            stage.close();
        });
    }

    private static List<String> names(ContextMenu m) {
        return m.getItems().stream().map(i -> i instanceof SeparatorMenuItem ? "—" : i.getText()).toList();
    }

    private static MenuItem item(ContextMenu m, String name) {
        return m.getItems().stream().filter(i -> name.equals(i.getText())).findFirst().orElseThrow();
    }

    @Test
    void hasCopyCutPasteThenCommandPaletteAndAbout() throws Exception {
        assertThat(onFx(() -> names(menu.menuFor(label)))).containsExactly("Copy", "Cut", "Paste", "Select all", "—",
                "Command palette", "About DFramework");
    }

    /** In a text box, the editing items JavaFX's own menu had are all kept. */
    @Test
    void aTextBoxKeepsItsEditingItems() throws Exception {
        assertThat(onFx(() -> names(menu.menuFor(field)))).containsExactly("Copy", "Cut", "Paste", "Delete",
                "Select all", "—", "Undo", "Redo", "—", "Command palette", "About DFramework");
    }

    @Test
    void copyCutAndPasteWorkInAnEditableBox() throws Exception {
        onFx(() -> {
            field.selectRange(0, 5);   // "hello"
            ContextMenu m = menu.menuFor(field);
            assertThat(item(m, "Copy").isDisable()).isFalse();
            assertThat(item(m, "Cut").isDisable()).isFalse();
            assertThat(item(m, "Paste").isDisable()).isFalse();
            item(m, "Cut").fire();
            assertThat(field.getText()).isEqualTo(" world");

            field.end();
            item(menu.menuFor(field), "Paste").fire();
            assertThat(field.getText()).isEqualTo(" worldhello");

            field.selectRange(1, 6);   // "world"
            item(menu.menuFor(field), "Copy").fire();
            field.home();
            item(menu.menuFor(field), "Paste").fire();
            assertThat(field.getText()).isEqualTo("world worldhello");

            item(menu.menuFor(field), "Undo").fire();
            assertThat(field.getText()).isEqualTo(" worldhello");
            item(menu.menuFor(field), "Select all").fire();
            assertThat(field.getSelectedText()).isEqualTo(" worldhello");
        });
    }

    @Test
    void cutAndPasteAreOffWhereTheTextCantBeEdited() throws Exception {
        onFx(() -> {
            readOnly.selectRange(0, 4);
            ContextMenu m = menu.menuFor(readOnly);
            assertThat(item(m, "Copy").isDisable()).isFalse();
            assertThat(item(m, "Cut").isDisable()).isTrue();
            assertThat(item(m, "Paste").isDisable()).isTrue();
            assertThat(item(m, "Delete").isDisable()).isTrue();

            ContextMenu onLabel = menu.menuFor(label);
            for (String name : List.of("Copy", "Cut", "Paste", "Select all")) {
                assertThat(item(onLabel, name).isDisable()).as(name).isTrue();
            }
        });
    }

    @Test
    void aboutOpensTheAppsOwnAboutBox() throws Exception {
        onFx(() -> item(menu.menuFor(label), "About DFramework").fire());
        onFx(() -> { });   // it waits for the menu to close
        assertThat(ran).containsExactly("about");
    }

    @Test
    void commandPaletteOpensTheWindowsPalette() throws Exception {
        onFx(() -> item(menu.menuFor(label), "Command palette").fire());
        assertThat(onFx(() -> palette.isOpen())).isTrue();   // once the menu has closed
    }

    /** A request over a text box opens this menu instead of JavaFX's built-in one: the request goes no further. */
    @Test
    void aTextBoxShowsOneMenuNotTwo() throws Exception {
        onFx(() -> {
            ContextMenuEvent e = request(field);
            Event.fireEvent(field, e);
            assertThat(menu.lastMenu()).isNotNull();
            assertThat(names(menu.lastMenu())).startsWith("Copy", "Cut", "Paste");
            assertThat(menu.showing()).isPresent();
        });
    }

    @Test
    void aControlWithItsOwnMenuKeepsItAndGetsOursAddedOnce() throws Exception {
        onFx(() -> {
            ContextMenu own = new ContextMenu(new MenuItem("Its own item"));
            label.setContextMenu(own);
            Event.fireEvent(label, request(label));
            own.hide();
            Event.fireEvent(label, request(label));
            own.hide();
            assertThat(menu.lastMenu()).isNull();
            assertThat(names(own)).containsExactly("Its own item", "—", "Command palette", "About DFramework");
        });
    }

    @Test
    void panelsAddTheirOwnItemsNearestFirst() throws Exception {
        onFx(() -> {
            DContextMenu.addItems(box, target -> List.of(new MenuItem("Box item")));
            DContextMenu.addItems(label, target -> List.of(new MenuItem("Label item for " + ((Label) target).getText())));
            DContextMenu.addItems(readOnly, target -> List.of());
            menu.addItems(target -> List.of(new MenuItem("Window item")));
            assertThat(names(menu.menuFor(label))).containsExactly("Copy", "Cut", "Paste", "Select all", "—",
                    "Label item for A label", "—", "Box item", "—", "Window item", "—", "Command palette",
                    "About DFramework");
            assertThat(names(menu.menuFor(readOnly))).contains("Box item", "Window item").doesNotContain("Label item for A label");
        });
    }

    @Test
    void installingTwiceGivesTheSameMenu() throws Exception {
        assertThat(onFx(() -> DContextMenu.install(stage, null))).isSameAs(menu);
        assertThat(onFx(() -> DContextMenu.of(label))).containsSame(menu);
    }

    private static ContextMenuEvent request(Node node) {
        var b = node.localToScreen(node.getBoundsInLocal());
        return new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED, 4, 4, b.getMinX() + 4, b.getMinY() + 4,
                false, new PickResult(node, 4, 4));
    }
}
