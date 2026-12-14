package com.dframework.fx.plugin;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.InstalledPlugins;
import com.dframework.core.plugin.PluginInfo;
import com.dframework.core.plugin.PluginInfo.State;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.fx.FxToolkit;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.nav.DOutlookBar;

/** Turning plugins on and off while the application runs, and changing their settings, as someone would. */
class FxPluginManagerTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/manager-" + UUID.randomUUID());
    private final List<String> calls = new ArrayList<>();
    private DOutlookBar bar;
    private FxPluginHost host;
    private FxPluginPane shown;

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @AfterEach
    void cleanUp() throws Exception {
        settings.removeNode();
    }

    private final class Sample implements FxPlugin {

        private final String name;

        Sample(String name) {
            this.name = name;
        }

        @Override
        public String id() {
            return "test." + name;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public List<PluginSetting> settings() {
            return name.equals("Plain") ? List.of() : List.of(PluginSetting.whole("size", "Size", "How big.", 10, 1, 99),
                    PluginSetting.choice("mood", "Mood", "How it feels.", "calm", Map.of("calm", "Calm")),
                    PluginSetting.namesFromFile("allow", "Allow", "What to offer."));
        }

        @Override
        public void onSettingsChanged() {
            calls.add("changed " + name);
        }

        @Override
        public Node createView(FxPluginContext context) {
            if (name.equals("Broken")) {
                throw new IllegalStateException("no database");
            }
            context.addCommand(name, "Do It", () -> { });
            return new Label("a view");
        }

        @Override
        public void dispose() {
            calls.add("dispose " + name);
        }
    }

    private List<FxPlugin> find(Consumer<String> skipped) {
        skipped.accept("a jar with a mistake in it");
        return List.of(new Sample("Broken"), new Sample("Plain"), new Sample("Sized"));
    }

    private void build() {
        bar = new DOutlookBar();
        bar.addGroup("Showcase").addItem("Home", null, () -> { });
        host = new FxPluginHost(AuditLog.inMemory(), settings);
        StackPane screens = new StackPane();
        host.addInstalled(bar, this::find, pane -> {
            if (pane.getParent() == null) {
                screens.getChildren().add(pane);
            }
            shown = pane;
        });
    }

    @Test
    void turnsAPluginOffAndOnAgain() throws Exception {
        onFx(() -> {
            build();
            assertThat(bar.getGroups().get(1).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Broken", "Plain", "Sized");
            assertThat(host.open("test.Plain", Map.of())).as("it has nothing to do with a request").isFalse();
            FxPluginPane first = host.getPanes().get(1);
            assertThat(first.isStarted()).isTrue();
            assertThat(host.getCommands()).hasSize(1);

            InstalledPlugins<FxPlugin, FxPluginPane> plugins = host.getInstalled().orElseThrow();
            plugins.setOn("test.Plain", false);
            assertThat(calls).containsExactly("dispose Plain");
            assertThat(first.getParent()).isNull();
            assertThat(bar.getSelectedItem().getText()).as("something else is on screen").isEqualTo("Home");
            assertThat(bar.getGroups().get(1).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Broken", "Sized");
            assertThat(host.canOpen("test.Plain")).isFalse();
            assertThat(host.getCommands()).as("taken back").isEmpty();
            assertThat(host.getPanes()).hasSize(2);

            plugins.setOn("test.Plain", true);
            assertThat(bar.getGroups().get(1).getItems()).extracting(DOutlookBar.Item::getText).as("in its old place")
                    .containsExactly("Broken", "Plain", "Sized");
            host.open("test.Plain", Map.of());
            assertThat(shown).isNotSameAs(first);
            assertThat(shown.getView()).isPresent();
        });
    }

    @Test
    void theManagerShowsAndChangesThem() throws Exception {
        onFx(() -> {
            build();
            host.open("test.Broken", Map.of());
            host.open("test.Sized", Map.of());
            FxPluginManager manager = new FxPluginManager(host);
            assertThat(manager.words()).contains("3 plugins.", "Couldn't be loaded: a jar with a mistake in it", "Broken", "no database");

            manager.table().getSelectionModel().select(2);
            assertThat(manager.words()).contains("test.Sized");
            assertThat(manager.field("allow")).as("only for an applet's file").isNull();
            DTextField size = (DTextField) manager.field("size");
            assertThat(size.getText()).isEqualTo("10");
            size.setText("42");
            assertThat(settings.node("test.Sized").get("size", "")).isEqualTo("42");
            assertThat(calls).contains("changed Sized");
            size.setText("420");
            assertThat(settings.node("test.Sized").get("size", "")).as("not allowed, so not saved").isNotEqualTo("420");

            manager.onSwitch().fire();
            List<PluginInfo> now = host.getInstalled().orElseThrow().list();
            assertThat(now).extracting(PluginInfo::state).containsExactly(State.FAILED, State.READY, State.OFF);
            assertThat(manager.words()).contains("3 plugins, 1 off.").contains("test.Sized");
            assertThat(manager.onSwitch().isSelected()).isFalse();
            manager.onSwitch().fire();
            assertThat(host.canOpen("test.Sized")).isTrue();
        });
    }

    @Test
    void staysOffNextTime() throws Exception {
        onFx(() -> {
            build();
            host.getInstalled().orElseThrow().setOn("test.Plain", false);
            build();
            assertThat(bar.getGroups().get(1).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Broken", "Sized");
            assertThatThrownBy(() -> host.addInstalled(bar, this::find, pane -> { })).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(() -> new FxPluginManager(new FxPluginHost(AuditLog.inMemory(), settings))).isInstanceOf(IllegalStateException.class);
        });
    }
}
