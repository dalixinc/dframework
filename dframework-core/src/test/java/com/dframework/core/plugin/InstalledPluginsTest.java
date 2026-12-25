package com.dframework.core.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.PluginInfo.State;

/** Turning plugins on and off, with no toolkit: a "view" here is just a note of what happened to it. */
class InstalledPluginsTest {

    private static final PluginSetting SIZE = PluginSetting.whole("size", "Size", "How big.", 10, 1, 99);

    private final Preferences node = Preferences.userRoot().node("com/dframework/test/installed-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final List<String> calls = new ArrayList<>();
    private final List<String> jars = new ArrayList<>(List.of("a", "b"));

    @AfterEach
    void cleanUp() throws Exception {
        node.removeNode();
    }

    private final class Sample implements Plugin {

        private final String id;

        Sample(String id) {
            this.id = id;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String name() {
            return "Plugin " + id;
        }

        @Override
        public List<PluginSetting> settings() {
            return List.of(SIZE);
        }

        @Override
        public void onSettingsChanged() {
            calls.add("changed " + id);
        }
    }

    private static final class View {
        private final Sample plugin;
        private boolean started;
        private Throwable failure;

        View(Sample plugin) {
            this.plugin = plugin;
        }
    }

    private InstalledPlugins<Sample, View> installed() {
        return new InstalledPlugins<>(new PluginEnvironment(audit, node), skipped -> {
            skipped.accept("broken.Plugin: no good");
            return jars.stream().map(Sample::new).toList();
        }, new InstalledPlugins.Screen<>() {

            @Override
            public void add(Sample plugin) {
                calls.add("add " + plugin.id());
            }

            @Override
            public View open(Sample plugin) {
                calls.add("open " + plugin.id());
                return new View(plugin);
            }

            @Override
            public void close(Sample plugin, View view) {
                assertThat(view.plugin).isSameAs(plugin);
                calls.add("close " + plugin.id());
            }

            @Override
            public boolean isStarted(View view) {
                return view.started;
            }

            @Override
            public Optional<Throwable> failure(View view) {
                return Optional.ofNullable(view.failure);
            }
        });
    }

    @Test
    void turnsOneOffAndRemembers() {
        InstalledPlugins<Sample, View> plugins = installed();
        assertThat(calls).containsExactly("add a", "open a", "add b", "open b");
        calls.clear();
        assertThat(plugins.setOn("a", false)).isTrue();
        assertThat(plugins.setOn("a", false)).as("already").isTrue();
        assertThat(calls).containsExactly("close a");
        assertThat(plugins.list()).extracting(PluginInfo::state).containsExactly(State.OFF, State.READY);
        assertThat(audit.recent("a")).extracting(AuditLog.Entry::action).containsExactly("turn-off");

        calls.clear();
        assertThat(installed().list()).extracting(PluginInfo::isOn).containsExactly(false, true);
        assertThat(calls).as("still has its place, but isn't opened").containsExactly("add a", "add b", "open b");
    }

    @Test
    void turningOneOnAgainUsesANewCopy() {
        InstalledPlugins<Sample, View> plugins = installed();
        Sample before = plugins.views().get(0).plugin;
        plugins.setOn("a", false);
        assertThat(plugins.views()).hasSize(1);
        assertThat(plugins.setOn("a", true)).isTrue();
        assertThat(plugins.views().get(0).plugin).isNotSameAs(before);
        assertThat(installed().list()).allMatch(PluginInfo::isOn);

        plugins.setOn("b", false);
        jars.remove("b");
        assertThat(plugins.setOn("b", true)).as("its jar has gone").isFalse();
        assertThat(plugins.list().get(1).isOn()).isFalse();
    }

    @Test
    void saysHowEachIsGettingOn() {
        InstalledPlugins<Sample, View> plugins = installed();
        plugins.views().get(0).started = true;
        plugins.views().get(1).started = true;
        plugins.views().get(1).failure = new IllegalStateException("no database");
        assertThat(plugins.list()).extracting(PluginInfo::state).containsExactly(State.RUNNING, State.FAILED);
        assertThat(PluginManagerText.about(plugins.list().get(1))).contains("no database").contains("off and on");
        assertThat(PluginManagerText.summary(plugins.list(), plugins.skipped()))
                .isEqualTo("2 plugins.\nCouldn't be loaded: broken.Plugin: no good");
    }

    @Test
    void findsNewOnesAndLeavesTheRestAlone() {
        InstalledPlugins<Sample, View> plugins = installed();
        Sample before = plugins.views().get(0).plugin;
        calls.clear();
        assertThat(plugins.findNew()).as("nothing new").isEmpty();
        assertThat(calls).isEmpty();

        jars.add("c");
        assertThat(plugins.findNew()).containsExactly("c");
        assertThat(calls).containsExactly("add c", "open c");
        assertThat(plugins.list()).extracting(PluginInfo::id).containsExactly("a", "b", "c");
        assertThat(plugins.views().get(0).plugin).as("kept, not replaced").isSameAs(before);
        assertThat(plugins.skipped()).as("told once, not again").containsExactly("broken.Plugin: no good");
    }

    @Test
    void aNewOneThatsOffGetsItsPlaceButIsntOpened() {
        new PluginEnvironment(audit, node).setOn("c", false);
        InstalledPlugins<Sample, View> plugins = installed();
        calls.clear();
        jars.add("c");
        plugins.findNew();
        assertThat(calls).containsExactly("add c");
        assertThat(plugins.list().get(2).isOn()).isFalse();
    }

    @Test
    void showsTheFileAPluginWasMadeFromInPlaceOfItsJar(@TempDir Path folder) {
        Path design = folder.resolve("book-finder.json");
        Plugin made = new Plugin() {
            @Override
            public String id() {
                return "made";
            }

            @Override
            public String name() {
                return "Made";
            }

            @Override
            public Optional<Path> source() {
                return Optional.of(design);
            }
        };
        assertThat(PluginInfo.fileOf(made)).contains(design);
        assertThat(PluginInfo.fileOf(new Sample("a"))).as("a class's own jar or folder").isPresent().get()
                .isNotEqualTo(design);
    }

    @Test
    void skipsASecondPluginWithTheSameId() {
        jars.add("a");
        assertThat(installed().list()).hasSize(2);
        assertThat(installed().skipped()).anyMatch(problem -> problem.contains("already a plugin with the id a"));
    }

    @Test
    void changesSettingsOnOrOffAndTellsOnlyARunningPlugin() {
        InstalledPlugins<Sample, View> plugins = installed();
        calls.clear();
        assertThat(plugins.change("a", SIZE, "20")).isTrue();
        assertThat(calls).as("not started yet").isEmpty();
        plugins.views().get(0).started = true;
        assertThat(plugins.change("a", SIZE, "30")).isTrue();
        assertThat(plugins.change("a", SIZE, "300")).isFalse();
        assertThat(calls).containsExactly("changed a");
        plugins.setOn("a", false);
        assertThat(SIZE.read(plugins.settings("a"))).as("kept while it's off").isEqualTo("30");
        assertThatThrownBy(() -> plugins.setOn("c", true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readsTheVersionFromTheJar(@TempDir Path folder) throws Exception {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.IMPLEMENTATION_VERSION, "1.2.3");
        Path jar = folder.resolve("plugin.jar");
        try (OutputStream out = Files.newOutputStream(jar)) {
            new JarOutputStream(out, manifest).close();
        }
        assertThat(PluginInfo.versionIn(jar)).isEqualTo("1.2.3");
        assertThat(PluginInfo.versionIn(folder)).as("classes in a folder").isEmpty();
        assertThat(installed().list().get(0).file()).isNotEmpty();
    }
}
