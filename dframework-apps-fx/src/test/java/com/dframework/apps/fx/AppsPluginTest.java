package com.dframework.apps.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.apps.App;
import com.dframework.apps.AppData;
import com.dframework.apps.AppManager;
import com.dframework.apps.AppsInfo;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;

class AppsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/apps-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final String name = "dfw-fx-test-" + UUID.randomUUID().toString().substring(0, 8);

    @TempDir
    Path root;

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
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        ProcessHandle.allProcesses().filter(p -> p.info().commandLine().orElse("").contains(name))
                .forEach(ProcessHandle::destroyForcibly);
        settings.removeNode();
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    /**
     * Waits up to a minute until {@code wanted} holds once the view is idle,
     * pressing Refresh between looks.
     */
    private static void await(AppsView view, Predicate<AppsView> wanted) throws Exception {
        await(view, true, wanted);
    }

    /**
     * Waits until what an action shows by itself, its result or the app that
     * owns a process, is there once the view is idle, without pressing
     * Refresh: a Refresh finishing after it would clear the status line.
     */
    private static void awaitStatus(AppsView view, Predicate<AppsView> wanted) throws Exception {
        await(view, false, wanted);
    }

    private static void await(AppsView view, boolean relist, Predicate<AppsView> wanted) throws Exception {
        long deadline = System.currentTimeMillis() + 60_000;   // generous: listing apps is slow under a busy parallel build
        while (true) {
            while (onFx(view::isBusy)) {
                assertThat(System.currentTimeMillis()).as("still busy: " + onFx(view::statusText)).isLessThan(deadline);
                Thread.sleep(50);
            }
            if (onFx(() -> wanted.test(view))) {
                return;
            }
            assertThat(System.currentTimeMillis()).as("waited too long; status: " + onFx(view::statusText))
                    .isLessThan(deadline);
            Thread.sleep(100);
            if (relist) {
                onFx(() -> {
                    view.refresh();
                    return null;
                });
            }
        }
    }

    private static App shown(AppsView view, String id) {
        return view.shownApps().stream().filter(a -> a.entry().id().equals(id)).findFirst().orElseThrow();
    }

    private AppManager throwawayEngine() throws Exception {
        Path home = root.resolve("home");
        Path script = Files.createDirectories(root.resolve("bin")).resolve(name);
        Files.writeString(script, "#!/bin/sh\ntrap 'exit 0' TERM\nwhile :; do sleep 0.2; done\n");
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
        Path apps = Files.createDirectories(home.resolve(".local/share/applications"));
        Files.writeString(apps.resolve(name + ".desktop"), "[Desktop Entry]\nType=Application\nName=Test App\nExec="
                + script + "\n");
        Map<String, String> env = new HashMap<>();
        env.put("PATH", System.getenv().getOrDefault("PATH", "/usr/bin:/bin"));
        env.put("XDG_DATA_HOME", home.resolve(".local/share").toString());
        env.put("XDG_DATA_DIRS", Files.createDirectories(root.resolve("nothing")).toString());
        long uid = ((Number) Files.getAttribute(Path.of("/proc/self"), "unix:uid")).longValue();
        return new AppManager(home, env, uid, ProcessHandle.current().pid(), Clock.systemUTC());
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        List<FxPlugin> plugins = FxPluginHost.discover();

        assertThat(plugins).anySatisfy(p -> {
            assertThat(p).isInstanceOf(AppsPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.apps");
            assertThat(p.name()).isEqualTo("App Manager");
            assertThat(p.iconUrl()).isNotNull();
        });
    }

    @Test
    void startsQuitsAndResetsAnAppAuditingEveryCommand() throws Exception {
        assumeTrue(AppManager.isSupported() && !AppManager.isWindows(), "runs a shell script: needs Linux, ps and kill");
        AppManager engine = throwawayEngine();
        Path settingsDir = Files.createDirectories(engine.home().resolve(".config").resolve(name));
        AppsPlugin plugin = new AppsPlugin(() -> engine);
        AppsView view = onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            AppsView v = (AppsView) pane.getView().orElseThrow();
            v.answerQuestionsWith(q -> true, (app, found) -> Optional.of(found.stream()
                    .filter(i -> i.kind() != AppData.Kind.DCONF).toList()));
            v.setRunningOnly(false);
            v.onShow();
            return v;
        });
        assertThat(host.getCommands()).extracting(PluginCommand::name).containsExactly("Refresh Apps",
                "Quit Selected App", "Restart Selected App", "Show Services", "Show or Hide Under the Hood");
        String id = name + ".desktop";
        await(view, v -> v.shownApps().stream().anyMatch(a -> a.entry().id().equals(id)));

        onFx(() -> {
            view.select(id);
            assertThat(view.commandPreview()).startsWith("gio launch ");
            view.startSelected();
            return null;
        });
        await(view, v -> shown(v, id).isRunning());
        App running = onFx(() -> {
            view.select(id);
            return shown(view, id);
        });
        assertThat(onFx(view::commandPreview)).isEqualTo("kill -TERM " + running.roots().get(0));

        // Another plugin, such as Port Watch, asks for the app that owns one of its processes.
        long pid = running.roots().get(0);
        onFx(() -> {
            assertThat(plugin.onRequest(Map.of(AppsInfo.PID_REQUEST, "nope"))).isFalse();
            assertThat(plugin.onRequest(Map.of(AppsInfo.PID_REQUEST, Long.toString(pid),
                    AppsInfo.PROGRAM_REQUEST, "sh"))).isTrue();
            return null;
        });
        awaitStatus(view, v -> v.statusText().startsWith("Process " + pid));
        assertThat(onFx(view::statusText)).isEqualTo("Process " + pid + " (sh) belongs to Test App.");
        assertThat(onFx(view::selectedApp)).get().extracting(a -> a.entry().id()).isEqualTo(id);
        onFx(() -> plugin.onRequest(Map.of(AppsInfo.PID_REQUEST, "999999999")));
        awaitStatus(view, v -> v.statusText().startsWith("Process 999999999"));
        assertThat(onFx(view::statusText)).contains("isn't part of an app");
        onFx(() -> {
            view.select(id);
            return null;
        });

        onFx(() -> {
            view.quitSelected();
            return null;
        });
        await(view, v -> !shown(v, id).isRunning());
        assertThat(audit.recent(AppsInfo.ID)).anySatisfy(e -> {
            assertThat(e.action()).isEqualTo(AppsInfo.QUIT_ACTION);
            assertThat(e.details().get("command")).isEqualTo("kill -TERM " + running.roots().get(0));
            assertThat(e.details().get("outcome")).isEqualTo("ok");
        });

        onFx(() -> {
            view.select(id);
            view.resetSelected();
            return null;
        });
        awaitStatus(view, v -> v.lastResult().map(r -> r.action().equals(AppsInfo.RESET_ACTION)).orElse(false));
        assertThat(onFx(view::statusText)).startsWith("Test App was reset.");
        assertThat(settingsDir).doesNotExist();
        assertThat(engine.backups(running.entry())).hasSize(1);
    }
}
