package com.dframework.fx.plugin;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.FxToolkit;
import com.dframework.fx.nav.DOutlookBar;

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

    @Test
    void fillsAnOutlookBarByCategoryWithoutStartingAnything() throws Exception {
        onFx(() -> {
            DOutlookBar bar = new DOutlookBar();
            bar.addGroup("Showcase");
            FxPlugin tool = new FxPlugin() {
                public String id() { return "tool"; }
                public String name() { return "Tool"; }
                public String category() { return "Showcase"; }
                public Node createView(FxPluginContext context) { return new Label("tool"); }
            };
            List<FxPluginPane> shown = new ArrayList<>();

            List<FxPluginPane> panes = host.addToOutlookBar(bar, List.of(plugin("one", false), tool), shown::add);

            assertThat(bar.getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("Showcase", "Plugins");
            assertThat(bar.getGroups().get(0).getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Tool");
            assertThat(bar.getGroups().get(1).getItems()).extracting(DOutlookBar.Item::getText)
                    .containsExactly("Plugin one");
            assertThat(panes).allMatch(p -> !p.isStarted());

            bar.setSelectedItem(bar.getGroups().get(1).getItems().get(0));
            assertThat(shown).containsExactly(panes.get(0));
        });
    }

    @Test
    void pluginsGetTheirJewelOnTheBarAndFollowTheIconSet() throws Exception {
        FxToolkit.onFx(() -> {
            DOutlookBar bar = new DOutlookBar();
            host.addToOutlookBar(bar, List.of(new FxPlugin() {
                public String id() { return "dig"; }
                public String name() { return "DNS Dig"; }
                public String iconId() { return "dns-dig"; }
                public Node createView(FxPluginContext context) { return new Label(); }
            }), pane -> { });
            DOutlookBar.Item item = bar.getGroups().get(0).getItems().get(0);
            try {
                assertThat(item.getIcon().getUrl()).contains("/jewels/");
                assertThat(item.getPaletteIcon().getUrl()).contains("/spectrum/").contains("/dns-dig.png");

                DIcons.setIconSet(IconSet.SPECTRUM);
                assertThat(item.getIcon().getUrl()).contains("/spectrum/");

                DIcons.setIconSet(IconSet.CLASSIC);
                assertThat(item.getIcon()).as("the plugin's own, here none").isNull();
                assertThat(item.getPaletteIcon()).isNull();
            } finally {
                DIcons.setIconSet(IconSet.JEWELS);
            }
            return null;
        });
    }

    @Test
    void onePluginCanOpenAnotherWithARequest() throws Exception {
        onFx(() -> {
            DOutlookBar bar = new DOutlookBar();
            List<Map<String, String>> heard = new ArrayList<>();
            FxPluginContext[] asker = new FxPluginContext[1];
            FxPlugin target = new FxPlugin() {
                public String id() { return "target"; }
                public String name() { return "Target"; }
                public Node createView(FxPluginContext c) { return new Label(); }
                public boolean onRequest(Map<String, String> request) {
                    heard.add(request);
                    return request.containsKey("pid");
                }
            };
            FxPlugin from = new FxPlugin() {
                public String id() { return "asker"; }
                public String name() { return "Asker"; }
                public Node createView(FxPluginContext c) { asker[0] = c; return new Label(); }
            };
            List<FxPluginPane> shown = new ArrayList<>();
            List<FxPluginPane> panes = host.addToOutlookBar(bar, List.of(from, target), shown::add);
            panes.get(0).start();

            assertThat(asker[0].canOpen("target")).isTrue();
            assertThat(asker[0].canOpen("missing")).isFalse();

            assertThat(asker[0].open("target", Map.of("pid", "42"))).isTrue();
            assertThat(shown).containsExactly(panes.get(1));
            assertThat(bar.getSelectedItem().getText()).isEqualTo("Target");
            assertThat(heard).containsExactly(Map.of("pid", "42"));
            assertThat(asker[0].open("target", Map.of("colour", "blue"))).isFalse();
            assertThat(asker[0].open("missing", Map.of())).isFalse();
        });
    }
}
