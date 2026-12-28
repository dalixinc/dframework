package com.dframework.swing.applet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.prefs.Preferences;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.util.SwingIcons;

/** An application built from its file. */
class DAppletTest {

    private static final String FILE = """
            {"format": 1, "name": "Two of a Kind", "global": {"iconSet": "spectrum", "theme": "FlatLaf Dark"},
             "bar": [
               {"group": "First", "items": [
                 {"plugin": "test.plugin", "as": "Red", "with": "red"}, {"plugin": "test.plugin", "as": "Blue", "with": "blue"}]},
               {"group": "Second", "items": [{"plugin": "test.gone"}]}],
             "plugins": {"test.plugin": {
               "red": {"colour": "red", "fixed": ["colour"]}, "blue": {"colour": "blue"}}}}""";

    private final AuditLog audit = AuditLog.inMemory();
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/applet-" + UUID.randomUUID());
    /** What each running copy was given, by the colour it started with. */
    private final Map<String, PluginContext> running = new HashMap<>();

    private interface Work {
        void run() throws Exception;
    }

    private static void onUi(Work work) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                work.run();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }

    @AfterEach
    void cleanUp() throws Exception {
        settings.removeNode();
        DIcons.setIconSet(IconSet.JEWELS);
    }

    private final class Coloured implements DPlugin {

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
        public JComponent createView(PluginContext context) {
            running.put(context.preferences().get("colour", "none"), context);
            return new JLabel("a view");
        }
    }

    private DApplet applet(String file) throws Exception {
        return new DApplet(AppletReader.read("test.json", file), () -> List.of(new Coloured()), audit, settings);
    }

    @Test
    void buildsTheWindowFromTheFile() throws Exception {
        onUi(() -> {
            DApplet applet = applet(FILE);
            assertThat(applet.frame().getTitle()).isEqualTo("Two of a Kind");
            assertThat(DIcons.iconSet()).isEqualTo(IconSet.SPECTRUM);
            assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("First", "Second");
            assertThat(applet.bar().getGroups().get(0).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Red", "Blue");
            applet.dispose();
        });
    }

    @Test
    void theSamePluginTwiceKeepsItsSettingsApart() throws Exception {
        onUi(() -> {
            DApplet applet = applet(FILE);
            applet.host().getPanes().forEach(DPluginPane::start);
            assertThat(running).containsOnlyKeys("red", "blue");
            running.get("blue").preferences().put("colour", "green");
            running.get("red").preferences().put("colour", "green");
            assertThat(running.get("blue").preferences().get("colour", "")).isEqualTo("green");
            assertThat(running.get("red").preferences().get("colour", "")).as("fixed").isEqualTo("red");
            assertThat(running.get("red").configured("colour")).get().satisfies(value -> assertThat(value.fixed()).isTrue());

            assertThat(applet.host().open("test.plugin#blue", Map.of())).isTrue();
            assertThat(applet.bar().getSelectedItem().orElseThrow().getText()).isEqualTo("Blue");
            assertThat(applet.host().open("test.plugin", Map.of())).as("by its id alone: the first").isTrue();
            assertThat(applet.bar().getSelectedItem().orElseThrow().getText()).isEqualTo("Red");
            applet.dispose();
        });
    }

    @Test
    void aMissingPluginIsShownAsMissing() throws Exception {
        onUi(() -> {
            DApplet applet = applet(FILE);
            assertThat(applet.bar().getGroups().get(1).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("test.gone");
            DPluginPane pane = applet.host().getPanes().get(2);
            pane.start();
            assertThat(pane.getView()).get().isInstanceOfSatisfying(JTextArea.class,
                    text -> assertThat(text.getText()).contains("isn't installed: test.gone"));
            assertThat(applet.host().canOpen("test.gone")).isFalse();
            assertThat(applet.host().canOpen("test.plugin")).isTrue();
            applet.dispose();
        });
    }

    @Test
    void refusesWhatItDoesntUnderstand() throws Exception {
        onUi(() -> {
            assertThatThrownBy(() -> applet(FILE.replace("\"colour\": \"blue\"", "\"color\": \"blue\"")))
                    .isInstanceOf(AppletException.class)
                    .hasMessage("Two of a Kind: \"color\" in test.plugin, blue: it only knows about colours.");
            assertThatThrownBy(() -> applet(FILE.replace("FlatLaf Dark", "Plaid"))).isInstanceOf(AppletException.class)
                    .hasMessageContaining("no theme called \"Plaid\"").hasMessageContaining("FlatLaf Dark");
        });
    }

    @Test
    void eachItemHasItsOwnIconColour() throws Exception {
        onUi(() -> {
            DApplet applet = applet(FILE.replace("\"as\": \"Red\"", "\"as\": \"Red\", \"colour\": \"ruby\""));
            DOutlookBar.Item red = applet.bar().getGroups().get(0).getItems().get(0);
            DOutlookBar.Item blue = applet.bar().getGroups().get(0).getItems().get(1);
            for (IconSet set : List.of(IconSet.JEWELS, IconSet.SPECTRUM)) {
                DIcons.setIconSet(set);
                int size = DIcons.barIconSize(set);
                assertThat(pixels(red.getIcon())).as("%s", set)
                        .isEqualTo(pixels(SwingIcons.large("os-commander", size, IconColour.RUBY).orElseThrow()));
                assertThat(pixels(blue.getIcon())).as("%s: left out, so its usual one", set)
                        .isEqualTo(pixels(SwingIcons.large("os-commander", size).orElseThrow())).isNotEqualTo(pixels(red.getIcon()));
                assertThat(pixels(red.getPaletteIcon())).isNotEqualTo(pixels(blue.getPaletteIcon()));
            }
            DIcons.setIconSet(IconSet.CLASSIC);
            assertThat(red.getIcon()).as("Classic has no colours, so the normal icon").isNotNull();
            assertThat(pixels(red.getIcon())).isEqualTo(pixels(blue.getIcon()));
            applet.dispose();
        });
    }

    private static int[] pixels(Icon icon) {
        BufferedImage image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @Test
    void anAppDeckCanAddToTheTopOfItsFileMenu() throws Exception {
        onUi(() -> {
            List<String> done = new ArrayList<>();
            DApplet applet = applet(FILE)
                    .addFileCommand("Open...", KeyStroke.getKeyStroke("ctrl O"), () -> done.add("open"))
                    .addFileCommand("Save", null, () -> done.add("save"));
            JMenu file = applet.frame().getJMenuBar().getMenu(0);
            List<String> words = new ArrayList<>();
            for (int i = 0; i < file.getItemCount(); i++) {
                JMenuItem item = file.getItem(i);
                words.add(item == null ? "-" : item.getText());
            }
            assertThat(words).containsExactly("Open...", "Save", "-", "Command Palette...", "-", "Exit");
            assertThat(file.getItem(0).getAccelerator()).isEqualTo(KeyStroke.getKeyStroke("ctrl O"));
            file.getItem(1).doClick(0);
            file.getItem(0).doClick(0);
            assertThat(done).containsExactly("save", "open");
            applet.dispose();
        });
    }
}
