package com.dframework.fx.plugin;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import javafx.scene.Node;
import javafx.scene.control.Label;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.InstalledPlugins;
import com.dframework.fx.FxToolkit;
import com.dframework.fx.nav.DOutlookBar;

/** Plugins made from files: {@link FxPluginSource}, and a plugin asking the host to find new ones. */
class FxPluginSourceTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/fx-sources-" + UUID.randomUUID());
    private final FxPluginHost host = new FxPluginHost(AuditLog.inMemory(), settings);

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @AfterEach
    void removeSettings() throws Exception {
        settings.removeNode();
    }

    /** A plugin a {@link Source} makes, keeping the context it's given. */
    static final class Made implements FxPlugin {
        static FxPluginContext context;
        private final String id;

        Made(String id) {
            this.id = id;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String name() {
            return "Made " + id;
        }

        @Override
        public String category() {
            return "Made";
        }

        @Override
        public Node createView(FxPluginContext given) {
            context = given;
            return new Label(id);
        }
    }

    /** Gives a {@link Made} plugin for each id in {@link #ids}, and says it skipped "half.json". */
    public static final class Source implements FxPluginSource {
        static final List<String> ids = new ArrayList<>();

        @Override
        public List<FxPlugin> plugins(Consumer<String> skipped) {
            skipped.accept("half.json: it isn't finished");
            return ids.stream().<FxPlugin>map(Made::new).toList();
        }
    }

    /** Fails, as a broken source might. */
    public static final class FailingSource implements FxPluginSource {
        @Override
        public List<FxPlugin> plugins(Consumer<String> skipped) {
            throw new IllegalStateException("can't read its folder");
        }
    }

    @Test
    void findsThePluginsSourcesGiveSortedWithTheOthers(@TempDir Path folder) throws Exception {
        Path services = Files.createDirectories(folder.resolve("META-INF/services"));
        Files.writeString(services.resolve(FxPluginSource.class.getName()),
                Source.class.getName() + "\n" + FailingSource.class.getName() + "\n");
        Source.ids.clear();
        Source.ids.addAll(List.of("made.b", "made.a", "bad/id"));
        List<String> skipped = new ArrayList<>();
        try (URLClassLoader loader = new URLClassLoader(new URL[] {folder.toUri().toURL()},
                FxPluginSourceTest.class.getClassLoader())) {
            List<FxPlugin> plugins = FxPluginHost.discover(loader, skipped::add);
            assertThat(plugins).extracting(FxPlugin::id).contains("made.a", "made.b").doesNotContain("bad/id");
            assertThat(plugins).extracting(FxPlugin::name).containsSubsequence("Made made.a", "Made made.b");
        }
        assertThat(skipped).anyMatch(line -> line.equals("half.json: it isn't finished"))
                .anyMatch(line -> line.startsWith("Made bad/id: Plugin id must be"))
                .anyMatch(line -> line.contains("FailingSource") && line.contains("can't read its folder"));
    }

    @Test
    void aPluginCanAskTheHostToFindNewOnes() throws Exception {
        Source.ids.clear();
        Source.ids.add("made.a");
        onFx(() -> {
            DOutlookBar bar = new DOutlookBar();
            InstalledPlugins<FxPlugin, FxPluginPane> installed = host.addInstalled(bar,
                    skipped -> new Source().plugins(skipped), pane -> { });
            installed.views().stream().filter(pane -> pane.getPlugin().id().equals("made.a")).findFirst()
                    .orElseThrow().start();
            assertThat(host.canOpen("made.b")).isFalse();

            Source.ids.add("made.b");
            Made.context.findNewPlugins();

            assertThat(host.canOpen("made.b")).isTrue();
            assertThat(installed.skipped()).filteredOn(line -> line.startsWith("half.json")).hasSize(1);
            return null;
        });
    }
}
