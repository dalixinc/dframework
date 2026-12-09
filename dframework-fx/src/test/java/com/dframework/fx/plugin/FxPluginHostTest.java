package com.dframework.fx.plugin;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.FxToolkit;

class FxPluginHostTest {

    private final AuditLog audit = AuditLog.inMemory();
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/fx-plugins-" + UUID.randomUUID());
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final List<String> calls = new ArrayList<>();

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @AfterEach
    void removeSettings() throws Exception {
        settings.removeNode();
    }

    private FxPlugin plugin(String id, boolean broken) {
        return new FxPlugin() {
            public String id() { return id; }
            public String name() { return "Plugin " + id; }
            public void onShow() { calls.add(id + ":show"); }
            public void onHide() { calls.add(id + ":hide"); }
            public void dispose() { calls.add(id + ":dispose"); }

            public Node createView(FxPluginContext context) {
                calls.add(id + ":create");
                if (broken) {
                    throw new IllegalStateException("database driver missing");
                }
                context.preferences().put("seen", "yes");
                context.addCommand("Tests", "Say Hello", () -> calls.add(id + ":hello"));
                return new Label("view of " + id);
            }
        };
    }

    @Test
    void startsWhenShownInAWindowAndFollowsCardSwitching() throws Exception {
        onFx(() -> {
            FxPluginPane first = host.mount(plugin("one", false));
            FxPluginPane second = host.mount(plugin("two", false));
            second.setVisible(false);
            StackPane cards = new StackPane(first, second);
            assertThat(first.isStarted()).as("not started before it is on screen").isFalse();

            Stage stage = new Stage();
            stage.setScene(new Scene(cards, 300, 200));
            stage.show();
            try {
                assertThat(first.getView()).get().isInstanceOf(Label.class);
                assertThat(second.isStarted()).as("hidden card stays unstarted").isFalse();

                first.setVisible(false);
                second.setVisible(true);
                stage.hide();
            } finally {
                stage.close();
            }
            assertThat(calls).containsExactly("one:create", "one:show", "one:hide",
                    "two:create", "two:show", "two:hide");
        });
    }

    @Test
    void sharesSettingsAuditAndCommandsThroughTheNeutralServices() throws Exception {
        onFx(() -> {
            FxPluginPane pane = host.mount(plugin("one", false));
            pane.start();

            assertThat(settings.node("one").get("seen", null)).isEqualTo("yes");
            assertThat(audit.recent("one")).extracting(AuditLog.Entry::action).containsExactly("start");
            assertThat(host.getCommands()).singleElement().satisfies(c -> {
                assertThat(c).extracting(PluginCommand::pluginId, PluginCommand::category, PluginCommand::name)
                        .containsExactly("one", "Tests", "Say Hello");
                c.action().run();
            });
            assertThat(calls).contains("one:hello");
            assertThat(pane.getContext().node()).isSameAs(pane);
        });
    }

    @Test
    void aFailingPluginShowsItsErrorAndDisposeIsOnce() throws Exception {
        onFx(() -> {
            FxPluginPane broken = host.mount(plugin("bad", true));
            FxPluginPane good = host.mount(plugin("good", false));
            broken.start();
            good.start();

            assertThat(broken.isFailed()).isTrue();
            assertThat(broken.getCenter()).isInstanceOfSatisfying(TextArea.class,
                    t -> assertThat(t.getText()).contains("Plugin bad could not start", "database driver missing"));

            host.disposeAll();
            host.disposeAll();
            assertThat(calls).containsExactly("bad:create", "good:create", "good:dispose");
        });
    }
}
