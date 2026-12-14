package com.dframework.os.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.os.Fact;
import com.dframework.os.OsInfo;
import com.dframework.os.Probe;
import com.dframework.os.SystemInfo;

class OsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/os-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    @AfterEach
    void cleanUp() throws Exception {
        onUi(host::disposeAll);
        settings.removeNode();
    }

    private static void onUi(Runnable work) throws Exception {
        FutureTask<Void> task = new FutureTask<>(work, null);
        Platform.runLater(task);
        task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    /** The view, once it has looked at the tiny computer. */
    private OsView lookedAt() throws Exception {
        OsView[] view = new OsView[1];
        onUi(() -> {
            OsPlugin plugin = new OsPlugin(() -> new SystemInfo(new TinyComputer(), Clock.systemUTC()));
            List<FxPluginPane> panes = host.addToOutlookBar(new DOutlookBar(), List.of(plugin), pane -> { });
            panes.get(0).start();
            assertThat(panes.get(0).isFailed()).isFalse();
            view[0] = (OsView) panes.get(0).getView().orElseThrow();
            view[0].refresh();
        });
        // Looked for on the user-interface thread, so never halfway through being shown.
        boolean[] shown = new boolean[1];
        for (int i = 0; i < 1000 && !shown[0]; i++) {
            Thread.sleep(10);
            onUi(() -> shown[0] = !view[0].shownFacts().isEmpty());
        }
        return view[0];
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(OsPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.os");
            assertThat(p.iconId()).isEqualTo("os-commander");
        });
    }

    @Test
    void looksInTheBackgroundAndAuditsWhatItRan() throws Exception {
        OsView view = lookedAt();

        assertThat(view.statusText()).startsWith("Arch Linux (amd64). ").contains("not available here");
        assertThat(view.shownFacts()).extracting(Fact::name).contains("Processor", "Memory", "Java", "Screen");
        assertThat(audit.recent(OsInfo.ID)).filteredOn(e -> e.action().equals(OsInfo.INFO_ACTION)).singleElement()
                .satisfies(e -> assertThat(e.details()).containsEntry("command", "lscpu").containsEntry("outcome", "ok"));
    }

    @Test
    void theSelectedFactsCommandIsUnderTheHood() throws Exception {
        OsView view = lookedAt();
        assertThat(view.commandShown()).as("the first fact is selected").isEqualTo("cat /etc/os-release");
        onUi(() -> view.select("Memory"));
        assertThat(view.commandShown()).isEqualTo("free -h");
    }

    @Test
    void copiesEverythingAsText() throws Exception {
        List<String> copied = new ArrayList<>();
        OsView view = lookedAt();
        onUi(() -> {
            view.copyTo(copied::add);
            view.copyAll();
        });
        assertThat(copied).singleElement().satisfies(text -> assertThat(text)
                .contains("Arch Linux (amd64)").contains("Test CPU, 4 cores, 8 threads")
                .contains("Not available: /proc/meminfo couldn't be read"));
    }

    /** A made-up Linux computer with no programs but lscpu, so some facts are missing and one command is run. */
    private static final class TinyComputer implements Probe {

        @Override
        public String property(String name) {
            return Map.of("os.name", "Linux", "os.version", "6.1", "os.arch", "amd64", "user.name", "dale")
                    .getOrDefault(name, "");
        }

        @Override
        public String env(String name) {
            return name.equals("SHELL") ? "/bin/bash" : "";
        }

        @Override
        public Optional<String> read(String path) {
            return path.equals("/etc/os-release") ? Optional.of("PRETTY_NAME=\"Arch Linux\"\nID=arch\n") : Optional.empty();
        }

        @Override
        public Optional<String> realPath(String path) {
            return Optional.empty();
        }

        @Override
        public List<String> list(String folder) {
            return List.of();
        }

        @Override
        public boolean has(String program) {
            return false;
        }

        @Override
        public Space space(String path) {
            return new Space(0, 0, 0);
        }

        @Override
        public CommandRunner.Outcome run(List<String> command, Limits limits) {
            return new CommandRunner.Outcome(0, 7, false, false,
                    List.of("CPU(s): 8", "Model name: Test CPU", "Core(s) per socket: 4", "Socket(s): 1"));
        }
    }
}
