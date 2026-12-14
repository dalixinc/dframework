package com.dframework.fx.command;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.command.CommandSearch;
import com.dframework.fx.FxToolkit;
import com.dframework.fx.nav.DOutlookBar;

class DCommandPaletteTest {

    private final List<String> ran = new ArrayList<>();
    private Stage stage;
    private Button button;
    private MenuItem help;
    private DCommandPalette palette;

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @BeforeEach
    void setUp() throws Exception {
        onFx(() -> {
            MenuItem exit = new MenuItem("Exit");
            exit.setOnAction(e -> ran.add("exit"));
            exit.setAccelerator(new KeyCodeCombination(KeyCode.Q, KeyCombination.SHORTCUT_DOWN));
            MenuItem hidden = new MenuItem("Hidden");
            hidden.setVisible(false);
            MenuItem disabled = new MenuItem("Disabled");
            disabled.setDisable(true);
            Menu file = new Menu("File", null, exit, new SeparatorMenuItem(), hidden, disabled);

            CheckMenuItem wrap = new CheckMenuItem("Word Wrap");
            wrap.setSelected(true);
            MenuItem dracula = new MenuItem("Dracula");
            dracula.setOnAction(e -> ran.add("dracula"));
            MenuItem primerDark = new MenuItem("Primer Dark");
            primerDark.setOnAction(e -> ran.add("primer dark"));
            Menu themes = new Menu("Theme", null, dracula, primerDark);
            Menu view = new Menu("View", null, wrap, themes);

            help = new MenuItem("Help Contents");
            help.setOnAction(e -> ran.add("help"));
            Menu helpMenu = new Menu("Help", null, help);

            button = new Button("Somewhere to be");
            BorderPane root = new BorderPane(button);
            root.setTop(new MenuBar(file, view, helpMenu));
            stage = new Stage();
            stage.setScene(new Scene(root, 700, 450));
            stage.show();
            button.requestFocus();
            palette = DCommandPalette.install(stage);
        });
    }

    @AfterEach
    void tearDown() throws Exception {
        onFx(() -> {
            palette.close();
            stage.close();
        });
    }

    /** @param shortcut the key shortcuts use: Command on macOS, Ctrl elsewhere */
    private void press(KeyCode code, boolean shift, boolean shortcut) throws Exception {
        boolean mac = System.getProperty("os.name").startsWith("Mac");
        onFx(() -> stage.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, shortcut && !mac, false, shortcut && mac)));
    }

    /** Whether it has its window's focus. {@code isFocused} also needs the window to be in front, which macOS decides. */
    private static boolean hasFocus(Node node) {
        return node.getScene().getFocusOwner() == node;
    }

    private static List<String> texts(List<CommandSearch.Hit<Command>> hits) {
        return hits.stream().map(h -> h.command().searchText()).toList();
    }

    @Test
    void ctrlShiftPAndF1OpenAndCloseIt() throws Exception {
        assertThat(DCommandPalette.DEFAULT_SHORTCUTS).hasSize(2);
        press(KeyCode.P, true, true);
        assertThat(onFx(() -> palette.isOpen())).isTrue();
        assertThat(onFx(() -> hasFocus(palette.searchField()))).as("ready to type").isTrue();
        press(KeyCode.F1, false, false);
        assertThat(onFx(() -> palette.isOpen())).isFalse();
        assertThat(onFx(() -> hasFocus(button))).as("focus goes back").isTrue();
        press(KeyCode.F1, false, false);
        assertThat(onFx(() -> palette.isOpen())).isTrue();
    }

    @Test
    void aShortcutStepsAsideForAMenuItemUsingTheSameKey() throws Exception {
        onFx(() -> help.setAccelerator(new KeyCodeCombination(KeyCode.F1)));
        press(KeyCode.F1, false, false);
        assertThat(onFx(() -> palette.isOpen())).as("F1 is the app's Help").isFalse();
        press(KeyCode.P, true, true);
        assertThat(onFx(() -> palette.isOpen())).isTrue();
    }

    @Test
    void installingTwiceReturnsTheSamePaletteWithNewShortcuts() throws Exception {
        onFx(() -> {
            KeyCombination f2 = new KeyCodeCombination(KeyCode.F2);
            assertThat(DCommandPalette.install(stage, List.of(f2))).isSameAs(palette);
            assertThat(palette.getShortcuts()).containsExactly(f2);
            assertThat(DCommandPalette.of(button)).contains(palette);
            assertThatThrownBy(() -> palette.setShortcuts(List.of())).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void harvestsEnabledMenuItemsWithPathsShortcutsAndChecks() throws Exception {
        onFx(() -> {
            List<Command> all = palette.allCommands();
            assertThat(all).extracting(Command::searchText).containsExactly(
                    "File › Exit", "View › Word Wrap", "View › Theme › Dracula", "View › Theme › Primer Dark",
                    "Help › Help Contents");
            assertThat(all.get(0).shortcut()).isEqualTo(new KeyCodeCombination(KeyCode.Q, KeyCombination.SHORTCUT_DOWN));
            assertThat(all.get(1).checked()).isTrue();
            assertThat(all.get(0).checked()).isNull();
        });
    }

    @Test
    void typingAndEnterRunTheTopResultAndRememberIt() throws Exception {
        onFx(() -> {
            palette.open();
            palette.setQuery("pdark");
            assertThat(texts(palette.visibleResults())).first().isEqualTo("View › Theme › Primer Dark");
            palette.searchField().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                    false, false, false, false));
            assertThat(palette.isOpen()).isFalse();
        });
        onFx(() -> { });   // the command runs once the palette has gone
        assertThat(ran).containsExactly("primer dark");

        onFx(() -> {
            palette.open();
            assertThat(palette.visibleResults().get(0).recent()).isTrue();
            assertThat(texts(palette.visibleResults())).first().isEqualTo("View › Theme › Primer Dark");
        });
    }

    @Test
    void arrowsMoveTheSelectionAndEscClosesWithoutRunning() throws Exception {
        onFx(() -> {
            palette.open();
            palette.setQuery("theme");
            KeyEvent down = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.DOWN, false, false, false, false);
            palette.searchField().fireEvent(down);
            palette.runSelected();
        });
        onFx(() -> { });
        assertThat(ran).as("the second result").hasSize(1);

        onFx(() -> {
            palette.open();
            palette.setQuery("exit");
            palette.searchField().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                    false, false, false, false));
            assertThat(palette.isOpen()).isFalse();
        });
        onFx(() -> { });
        assertThat(ran).doesNotContain("exit");
    }

    @Test
    void addedCommandsSourcesAndTabsAreSearchable() throws Exception {
        TabPane pages = onFx(() -> {
            TabPane tabs = new TabPane(new Tab("Showcase"), new Tab("Calls"));
            Tab off = new Tab("Off");
            off.setDisable(true);
            tabs.getTabs().add(off);
            palette.addTabPane(tabs);
            palette.addCommand(Command.of("Data", "Refresh", () -> ran.add("refresh")));
            List<String> dynamic = new ArrayList<>(List.of("One"));
            palette.addSource(() -> dynamic.stream().map(n -> Command.of("Open", n, () -> { })).toList());
            palette.setIncludeMenuBar(false);

            assertThat(palette.allCommands()).extracting(Command::searchText)
                    .as("added commands, then sources in the order added")
                    .containsExactly("Data › Refresh", "Go to › Showcase", "Go to › Calls", "Open › One");
            dynamic.add("Two");
            assertThat(palette.allCommands()).extracting(Command::searchText).contains("Open › Two");

            palette.open();
            palette.setQuery("calls");
            palette.runSelected();
            return tabs;
        });
        assertThat(onFx(() -> pages.getSelectionModel().getSelectedItem().getText())).isEqualTo("Calls");
    }

    @Test
    void showsMatchedLettersInBoldAndSaysWhenNothingMatches() throws Exception {
        onFx(() -> {
            palette.open();
            palette.setQuery("dracula");
            palette.searchField().getScene().getRoot().applyCss();
            palette.searchField().getScene().getRoot().layout();
            List<String> bold = palette.searchField().getScene().getRoot().lookupAll(".d-match").stream()
                    .map(n -> ((javafx.scene.control.Label) n).getText()).toList();
            assertThat(bold).contains("Dracula");

            palette.setQuery("zzzz");
            assertThat(palette.visibleResults()).isEmpty();
        });
    }

    @Test
    void goesToEveryItemOfAnOutlookBar() throws Exception {
        onFx(() -> {
            DOutlookBar bar = new DOutlookBar();
            bar.addGroup("Showcase").addItem("Fields", null, () -> ran.add("fields"));
            bar.addGroup("Tracker 2").addItem("Time\nSheet", null, () -> ran.add("time sheet"));
            palette.setIncludeMenuBar(false);
            palette.addOutlookBar(bar);

            List<Command> commands = palette.allCommands();
            assertThat(commands).extracting(Command::searchText)
                    .containsExactly("Go to › Showcase › Fields", "Go to › Tracker 2 › Time Sheet");
            commands.get(1).action().run();
            assertThat(bar.getSelectedItem().getText()).isEqualTo("Time\nSheet");
            assertThat(ran).containsExactly("time sheet");
        });
    }

    @Test
    void runningACheckOrRadioItemTicksItAsAClickWould() throws Exception {
        onFx(() -> {
            CheckMenuItem wrap = new CheckMenuItem("Wrap");
            List<Boolean> seen = new ArrayList<>();
            wrap.setOnAction(e -> seen.add(wrap.isSelected()));
            javafx.scene.control.ToggleGroup sizes = new javafx.scene.control.ToggleGroup();
            javafx.scene.control.RadioMenuItem small = new javafx.scene.control.RadioMenuItem("Small");
            javafx.scene.control.RadioMenuItem large = new javafx.scene.control.RadioMenuItem("Large");
            small.setToggleGroup(sizes);
            large.setToggleGroup(sizes);
            small.setSelected(true);
            List<Command> commands = DCommandPalette.menuBarCommands(new MenuBar(new Menu("View", null, wrap, small, large)));

            commands.get(0).action().run();
            commands.get(0).action().run();
            commands.get(2).action().run();

            assertThat(seen).as("the handler sees the new state").containsExactly(true, false);
            assertThat(large.isSelected()).isTrue();
            assertThat(small.isSelected()).isFalse();
        });
    }

    @Test
    void outlookBarItemsShowTheirPaletteIconElseTheirBarIcon() throws Exception {
        FxToolkit.onFx(() -> {
            Image jewel = new WritableImage(48, 48);
            Image flat = new WritableImage(16, 16);
            DOutlookBar bar = new DOutlookBar();
            DOutlookBar.Group group = bar.addGroup("Showcase");
            group.addItem("Table", jewel, () -> { });
            group.addItem("Notes", jewel, () -> { }).setPaletteIcon(flat);

            assertThat(DCommandPalette.outlookBarCommands(bar)).extracting(Command::icon).containsExactly(jewel, flat);
            return null;
        });
    }
}
