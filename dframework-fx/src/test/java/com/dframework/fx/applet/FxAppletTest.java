package com.dframework.fx.applet;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.prefs.Preferences;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextArea;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.input.KeyCombination;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.fx.FxIcons;
import com.dframework.fx.FxToolkit;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.plugin.FxPluginPane;

/** An application built from its file. */
class FxAppletTest {

    private static final String FILE = """
            {"format": 1, "name": "Two of a Kind", "global": {"iconSet": "spectrum", "theme": "Nord Light"},
             "bar": [
               {"group": "First", "items": [
                 {"plugin": "test.plugin", "as": "Red", "with": "red"}, {"plugin": "test.plugin", "as": "Blue", "with": "blue"}]},
               {"group": "Second", "items": [{"plugin": "test.gone"}]}],
             "plugins": {"test.plugin": {
               "red": {"colour": "red", "fixed": ["colour"]}, "blue": {"colour": "blue"}}}}""";

    private final AuditLog audit = AuditLog.inMemory();
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/applet-" + UUID.randomUUID());
    /** What each running copy was given, by the colour it started with. */
    private final Map<String, FxPluginContext> running = new HashMap<>();

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @AfterEach
    void cleanUp() throws Exception {
        settings.removeNode();
        DIcons.setIconSet(IconSet.JEWELS);
    }

    private final class Coloured implements FxPlugin {

        @Override
        public String id() {
            return "test.plugin";
        }

        @Override
        public String name() {
            return "Coloured";
        }

        @Override
        public String iconId() {
            return "os-commander";
        }

        @Override
        public URL iconUrl() {
            return DIcons.spectrum("os-commander", 32, false).orElseThrow();   // for Classic
        }

        @Override
        public Optional<String> settingProblem(String setting, Object value) {
            return setting.equals("colour") ? Optional.empty() : Optional.of("it only knows about colours.");
        }

        @Override
        public boolean onRequest(Map<String, String> request) {
            return true;
        }

        @Override
        public Node createView(FxPluginContext context) {
            running.put(context.preferences().get("colour", "none"), context);
            return new Label("a view");
        }
    }

    private FxApplet applet(String file) throws Exception {
        return new FxApplet(AppletReader.read("test.json", file), () -> List.of(new Coloured()), audit, settings);
    }

    @Test
    void buildsTheWindowFromTheFile() throws Exception {
        onFx(() -> {
            FxApplet applet = applet(FILE);
            assertThat(applet.stage().getTitle()).isEqualTo("Two of a Kind");
            assertThat(DIcons.iconSet()).isEqualTo(IconSet.SPECTRUM);
            assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("First", "Second");
            assertThat(applet.bar().getGroups().get(0).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Red", "Blue");
            applet.dispose();
            return null;
        });
    }

    @Test
    void theSamePluginTwiceKeepsItsSettingsApart() throws Exception {
        onFx(() -> {
            FxApplet applet = applet(FILE);
            applet.host().getPanes().forEach(FxPluginPane::start);
            assertThat(running).containsOnlyKeys("red", "blue");
            running.get("blue").preferences().put("colour", "green");
            running.get("red").preferences().put("colour", "green");
            assertThat(running.get("blue").preferences().get("colour", "")).isEqualTo("green");
            assertThat(running.get("red").preferences().get("colour", "")).as("fixed").isEqualTo("red");
            assertThat(running.get("red").configured("colour")).get().satisfies(value -> assertThat(value.fixed()).isTrue());

            assertThat(applet.host().open("test.plugin#blue", Map.of())).isTrue();
            assertThat(applet.bar().getSelectedItem().getText()).isEqualTo("Blue");
            assertThat(applet.host().open("test.plugin", Map.of())).as("by its id alone: the first").isTrue();
            assertThat(applet.bar().getSelectedItem().getText()).isEqualTo("Red");
            applet.dispose();
            return null;
        });
    }

    @Test
    void aMissingPluginIsShownAsMissing() throws Exception {
        onFx(() -> {
            FxApplet applet = applet(FILE);
            assertThat(applet.bar().getGroups().get(1).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("test.gone");
            FxPluginPane pane = applet.host().getPanes().get(2);
            pane.start();
            assertThat(pane.getView()).get().isInstanceOfSatisfying(TextArea.class,
                    text -> assertThat(text.getText()).contains("isn't installed: test.gone"));
            assertThat(applet.host().canOpen("test.gone")).isFalse();
            assertThat(applet.host().canOpen("test.plugin")).isTrue();
            applet.dispose();
            return null;
        });
    }

    @Test
    void refusesWhatItDoesntUnderstand() throws Exception {
        onFx(() -> {
            assertThatThrownBy(() -> applet(FILE.replace("\"colour\": \"blue\"", "\"color\": \"blue\"")))
                    .isInstanceOf(AppletException.class)
                    .hasMessage("Two of a Kind: \"color\" in test.plugin, blue: it only knows about colours.");
            assertThatThrownBy(() -> applet(FILE.replace("Nord Light", "Plaid"))).isInstanceOf(AppletException.class)
                    .hasMessageContaining("no theme called \"Plaid\"").hasMessageContaining("Nord Light");
            return null;
        });
    }

    @Test
    void eachItemHasItsOwnIconColour() throws Exception {
        onFx(() -> {
            FxApplet applet = applet(FILE.replace("\"as\": \"Red\"", "\"as\": \"Red\", \"colour\": \"ruby\""));
            DOutlookBar.Item red = applet.bar().getGroups().get(0).getItems().get(0);
            DOutlookBar.Item blue = applet.bar().getGroups().get(0).getItems().get(1);
            for (IconSet set : List.of(IconSet.JEWELS, IconSet.SPECTRUM)) {
                DIcons.setIconSet(set);
                int size = DIcons.barIconSize(set);
                assertThat(pixels(red.getIcon())).as("%s", set)
                        .isEqualTo(pixels(FxIcons.large("os-commander", size, IconColour.RUBY).orElseThrow()));
                assertThat(pixels(blue.getIcon())).as("%s: left out, so its usual one", set)
                        .isEqualTo(pixels(FxIcons.large("os-commander", size).orElseThrow())).isNotEqualTo(pixels(red.getIcon()));
                assertThat(pixels(red.getPaletteIcon())).isNotEqualTo(pixels(blue.getPaletteIcon()));
            }
            DIcons.setIconSet(IconSet.CLASSIC);
            assertThat(red.getIcon()).as("Classic has no colours, so the normal icon").isNotNull();
            assertThat(pixels(red.getIcon())).isEqualTo(pixels(blue.getIcon()));
            applet.dispose();
            return null;
        });
    }

    private static int[] pixels(Image image) {
        int width = (int) image.getWidth();
        int[] pixels = new int[width * (int) image.getHeight()];
        image.getPixelReader().getPixels(0, 0, width, (int) image.getHeight(), PixelFormat.getIntArgbInstance(), pixels, 0, width);
        return pixels;
    }

    @Test
    void anAppDeckCanAddToTheTopOfItsFileMenu() throws Exception {
        onFx(() -> {
            List<String> done = new ArrayList<>();
            KeyCombination keys = KeyCombination.valueOf("Shortcut+O");
            FxApplet applet = applet(FILE).addFileCommand("Open...", keys, () -> done.add("open"))
                    .addFileCommand("Save", null, () -> done.add("save"));
            Menu file = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().get(0);
            assertThat(file.getItems()).extracting(item -> item instanceof SeparatorMenuItem ? "-" : item.getText())
                    .containsExactly("Open...", "Save", "-", "Exit");
            assertThat(file.getItems().get(0).getAccelerator()).isEqualTo(keys);
            file.getItems().get(1).fire();
            file.getItems().get(0).fire();
            assertThat(done).containsExactly("save", "open");
            applet.dispose();
            return null;
        });
    }
}
