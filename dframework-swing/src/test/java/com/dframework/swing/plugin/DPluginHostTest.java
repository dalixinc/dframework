package com.dframework.swing.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Component;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.core.plugin.InstalledPlugins;
import com.dframework.swing.nav.DOutlookBar;

class DPluginHostTest {

    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit);

    @BeforeEach
    void reset() {
        TestPlugins.Good.created = 0;
        TestPlugins.Good.shown = 0;
        TestPlugins.Good.disposed = 0;
    }

    @Test
    void discoversPluginsFromServiceFilesSortedByName() {
        List<DPlugin> plugins = DPluginHost.discover();

        assertThat(plugins).extracting(DPlugin::name).containsSubsequence("Broken Plugin", "Good Plugin");
    }

    /** A loader that also finds {@link TestPlugins.Source} and {@link TestPlugins.FailingSource}. */
    private static ClassLoader withSources(Path folder) throws Exception {
        Path services = Files.createDirectories(folder.resolve("META-INF/services"));
        Files.writeString(services.resolve(DPluginSource.class.getName()), TestPlugins.Source.class.getName() + "\n"
                + TestPlugins.FailingSource.class.getName() + "\n");
        return new URLClassLoader(new URL[] {folder.toUri().toURL()}, DPluginHostTest.class.getClassLoader());
    }

    @Test
    void findsThePluginsSourcesGiveSortedWithTheOthers(@TempDir Path folder) throws Exception {
        TestPlugins.Source.ids.clear();
        TestPlugins.Source.ids.addAll(List.of("made.b", "made.a", "bad/id"));
        List<String> skipped = new ArrayList<>();
        List<DPlugin> plugins = DPluginHost.discover(withSources(folder), skipped::add);

        assertThat(plugins).extracting(DPlugin::id).contains("made.a", "made.b", "test.good").doesNotContain("bad/id");
        assertThat(plugins).extracting(DPlugin::name).containsSubsequence("Made made.a", "Made made.b", "Good Plugin");
        assertThat(skipped).anyMatch(line -> line.equals("half.json: it isn't finished"))
                .anyMatch(line -> line.startsWith("Made bad/id: Plugin id must be"))
                .anyMatch(line -> line.contains("FailingSource") && line.contains("can't read its folder"));
    }

    @Test
    void aPluginCanAskTheHostToFindNewOnes(@TempDir Path folder) throws Exception {
        TestPlugins.Source.ids.clear();
        TestPlugins.Source.ids.add("made.a");
        ClassLoader loader = withSources(folder);
        DOutlookBar bar = new DOutlookBar();
        InstalledPlugins<DPlugin, DPluginPane> installed = host.addInstalled(bar,
                skipped -> DPluginHost.discover(loader, skipped), pane -> { });
        installed.views().stream().filter(pane -> pane.getPlugin().id().equals("made.a")).findFirst().orElseThrow()
                .start();
        assertThat(host.canOpen("made.b")).isFalse();

        TestPlugins.Source.ids.add("made.b");
        TestPlugins.Made.context.findNewPlugins();

        assertThat(host.canOpen("made.b")).isTrue();
        assertThat(bar.getGroups()).filteredOn(group -> group.getTitle().equals("Made")).singleElement()
                .satisfies(group -> assertThat(group.getItems()).extracting(DOutlookBar.Item::getText)
                        .containsExactly("Made made.a", "Made made.b"));
        assertThat(installed.skipped()).filteredOn(line -> line.startsWith("half.json")).hasSize(1);
    }

    @Test
    void viewIsCreatedOnlyWhenNeeded() {
        DPluginPane pane = host.mount(new TestPlugins.Good());
        assertThat(pane.isStarted()).isFalse();
        assertThat(TestPlugins.Good.created).isZero();

        pane.start();
        pane.start();

        assertThat(TestPlugins.Good.created).isEqualTo(1);
        assertThat(pane.getView()).get().isInstanceOf(JLabel.class);
        assertThat(audit.recent("test.good")).extracting(AuditLog.Entry::action).containsExactly("hello", "start");
    }

    @Test
    void aFailingPluginShowsItsErrorAndTheHostCarriesOn() {
        DPluginPane broken = host.mount(new TestPlugins.Broken());
        DPluginPane good = host.mount(new TestPlugins.Good());

        broken.start();
        good.start();

        assertThat(broken.isFailed()).isTrue();
        assertThat(broken.getView()).isEmpty();
        assertThat(contains(broken, JScrollPane.class)).as("error panel shown in place of the plugin").isTrue();
        assertThat(audit.recent("test.broken")).singleElement()
                .satisfies(e -> assertThat(e.details().get("error")).contains("database driver missing"));
        assertThat(good.isFailed()).isFalse();
    }

    @Test
    void disposeAllStopsStartedPluginsOnce() {
        DPluginPane started = host.mount(new TestPlugins.Good());
        host.mount(new TestPlugins.Good());   // never shown, so never started
        started.start();

        host.disposeAll();
        host.disposeAll();

        assertThat(TestPlugins.Good.disposed).isEqualTo(1);
    }

    @Test
    void fillsAnOutlookBarByCategory() {
        DOutlookBar bar = new DOutlookBar();
        bar.addGroup("Tests");
        DPluginPane[] shown = new DPluginPane[1];

        List<DPluginPane> panes = host.addToOutlookBar(bar,
                List.of(new TestPlugins.Good(), new DPlugin() {
                    public String id() { return "other"; }
                    public String name() { return "Other"; }
                    public JComponent createView(PluginContext c) { return new JLabel(); }
                }), pane -> shown[0] = pane);

        assertThat(bar.getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("Tests", "Plugins");
        bar.setSelectedItem(bar.getGroups().get(0).getItems().get(0));
        assertThat(shown[0]).isSameAs(panes.get(0));
    }

    @Test
    void rejectsIdsThatCannotNameSettings() {
        DPlugin bad = new DPlugin() {
            public String id() { return "has/slash"; }
            public String name() { return "Bad"; }
            public JComponent createView(PluginContext c) { return new JLabel(); }
        };

        assertThatThrownBy(() -> host.mount(bad)).isInstanceOf(IllegalArgumentException.class);
    }

    private static boolean contains(Component root, Class<?> type) {
        if (type.isInstance(root)) {
            return true;
        }
        if (root instanceof Container c) {
            for (Component child : c.getComponents()) {
                if (contains(child, type)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void pluginsGetTheirJewelOnTheBarAndFollowTheIconSet() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DOutlookBar bar = new DOutlookBar();
            host.addToOutlookBar(bar, List.of(new DPlugin() {
                public String id() { return "dig"; }
                public String name() { return "DNS Dig"; }
                public String iconId() { return "dns-dig"; }
                public JComponent createView(PluginContext c) { return new JLabel(); }
            }), pane -> { });
            DOutlookBar.Item item = bar.getGroups().get(0).getItems().get(0);
            try {
                assertThat(item.getIcon().getIconWidth()).as("a jewel").isEqualTo(48);
                assertThat(item.getPaletteIcon().getIconWidth()).as("the flat icon").isEqualTo(16);

                DIcons.setIconSet(IconSet.SPECTRUM);
                assertThat(item.getIcon().getIconWidth()).as("a flat icon").isEqualTo(32);

                DIcons.setIconSet(IconSet.CLASSIC);
                assertThat(item.getIcon()).as("the plugin's own, here none").isNull();
                assertThat(item.getPaletteIcon()).isNull();
            } finally {
                DIcons.setIconSet(IconSet.JEWELS);
            }
        });
    }

    @Test
    void onePluginCanOpenAnotherWithARequest() {
        DOutlookBar bar = new DOutlookBar();
        List<Map<String, String>> heard = new ArrayList<>();
        PluginContext[] asker = new PluginContext[1];
        DPlugin target = new DPlugin() {
            public String id() { return "target"; }
            public String name() { return "Target"; }
            public JComponent createView(PluginContext c) { return new JLabel(); }
            public boolean onRequest(Map<String, String> request) {
                heard.add(request);
                if (request.containsKey("boom")) {
                    throw new IllegalStateException("boom");
                }
                return request.containsKey("pid");
            }
        };
        DPlugin from = new DPlugin() {
            public String id() { return "asker"; }
            public String name() { return "Asker"; }
            public JComponent createView(PluginContext c) { asker[0] = c; return new JLabel(); }
        };
        DPluginPane[] shown = new DPluginPane[1];
        List<DPluginPane> panes = host.addToOutlookBar(bar, List.of(from, target), pane -> shown[0] = pane);
        DPluginPane loose = host.mount(new TestPlugins.Good());
        panes.get(0).start();

        assertThat(asker[0].canOpen("target")).isTrue();
        assertThat(asker[0].canOpen(loose.getPlugin().id())).as("not on a bar: nothing to bring forward").isFalse();
        assertThat(asker[0].canOpen("missing")).isFalse();
        assertThat(panes.get(1).isStarted()).isFalse();

        assertThat(asker[0].open("target", Map.of("pid", "42"))).isTrue();
        assertThat(shown[0]).as("brought forward").isSameAs(panes.get(1));
        assertThat(bar.getSelectedItem()).get().extracting(DOutlookBar.Item::getText).isEqualTo("Target");
        assertThat(panes.get(1).isStarted()).isTrue();
        assertThat(heard).containsExactly(Map.of("pid", "42"));

        assertThat(asker[0].open("target", Map.of("colour", "blue"))).as("not understood").isFalse();
        assertThat(asker[0].open("target", Map.of("boom", "1"))).as("a plugin that throws is contained").isFalse();
        assertThat(asker[0].open("missing", Map.of())).isFalse();
    }
}
