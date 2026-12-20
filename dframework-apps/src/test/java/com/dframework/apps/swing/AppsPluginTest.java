package com.dframework.apps.swing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.apps.App;
import com.dframework.apps.AppData;
import com.dframework.apps.AppManager;
import com.dframework.apps.AppsInfo;
import com.dframework.core.audit.AuditLog;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

class AppsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final String name = "dfw-swing-test-" + UUID.randomUUID().toString().substring(0, 8);

    @TempDir
    Path root;

    @AfterEach
    void cleanUp() throws Exception {
        ProcessHandle.allProcesses().filter(p -> p.info().commandLine().orElse("").contains(name))
                .forEach(ProcessHandle::destroyForcibly);
        settings.removeNode();
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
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
            while (onEdt(view::isBusy)) {
                assertThat(System.currentTimeMillis()).as("still busy: " + onEdt(view::statusText)).isLessThan(deadline);
                Thread.sleep(50);
            }
            if (onEdt(() -> wanted.test(view))) {
                return;
            }
            assertThat(System.currentTimeMillis()).as("waited too long; status: " + onEdt(view::statusText))
                    .isLessThan(deadline);
            Thread.sleep(100);
            if (relist) {
                onEdt(() -> {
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
    void isFoundByTheHostWithTheEnginesId() {
        assertThat(DPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(AppsPlugin.class);
            assertThat(p.id()).isEqualTo(AppsInfo.ID);
            assertThat(p.name()).isEqualTo("App Manager");
            assertThat(p.icon()).isNotNull();
        });
    }

    @Test
    void startsQuitsAndResetsAnAppAuditingEveryCommand() throws Exception {
        assumeTrue(AppManager.isSupported() && !AppManager.isWindows(), "runs a shell script: needs Linux, ps and kill");
        AppManager engine = throwawayEngine();
        Path settingsDir = Files.createDirectories(engine.home().resolve(".config").resolve(name));
        DPluginHost host = new DPluginHost(audit, settings);
        AppsPlugin plugin = new AppsPlugin(() -> engine);
        DPluginPane pane = onEdt(() -> host.mount(plugin));
        AppsView view = onEdt(() -> {
            pane.start();
            assertThat(pane.isFailed()).isFalse();
            AppsView v = (AppsView) pane.getView().orElseThrow();
            List<String> questions = new ArrayList<>();
            v.answerQuestionsWith(q -> questions.add(q), (app, found) -> java.util.Optional.of(found.stream()
                    .filter(i -> i.kind() != AppData.Kind.DCONF).toList()));
            v.setRunningOnly(false);
            v.onShow();
            return v;
        });
        String id = name + ".desktop";
        await(view, v -> v.shownApps().stream().anyMatch(a -> a.entry().id().equals(id)));

        onEdt(() -> {
            view.select(id);
            assertThat(view.commandPreview()).startsWith("gio launch ");
            view.startSelected();
            return null;
        });
        await(view, v -> shown(v, id).isRunning());
        App running = onEdt(() -> {
            view.select(id);
            return shown(view, id);
        });
        assertThat(onEdt(view::commandPreview)).isEqualTo("kill -TERM " + running.roots().get(0));

        // Another plugin, such as Port Watch, asks for the app that owns one of its processes.
        long pid = running.roots().get(0);
        onEdt(() -> {
            assertThat(plugin.onRequest(Map.of(AppsInfo.PID_REQUEST, "nope"))).isFalse();
            assertThat(plugin.onRequest(Map.of(AppsInfo.PID_REQUEST, Long.toString(pid),
                    AppsInfo.PROGRAM_REQUEST, "sh"))).isTrue();
            return null;
        });
        awaitStatus(view, v -> v.statusText().startsWith("Process " + pid));
        assertThat(onEdt(view::statusText)).isEqualTo("Process " + pid + " (sh) belongs to Test App.");
        assertThat(onEdt(view::selectedApp)).get().extracting(a -> a.entry().id()).isEqualTo(id);
        onEdt(() -> plugin.onRequest(Map.of(AppsInfo.PID_REQUEST, "999999999")));
        awaitStatus(view, v -> v.statusText().startsWith("Process 999999999"));
        assertThat(onEdt(view::statusText)).contains("isn't part of an app");
        onEdt(() -> {
            view.select(id);
            return null;
        });

        onEdt(() -> {
            view.quitSelected();   // its sleep counts as something it started, so it asks first
            return null;
        });
        await(view, v -> !shown(v, id).isRunning());
        assertThat(audit.recent(AppsInfo.ID)).anySatisfy(e -> {
            assertThat(e.action()).isEqualTo(AppsInfo.QUIT_ACTION);
            assertThat(e.details().get("command")).isEqualTo("kill -TERM " + running.roots().get(0));
            assertThat(e.details().get("outcome")).isEqualTo("ok");
        });
        assertThat(audit.recent(AppsInfo.ID)).anySatisfy(e -> {
            assertThat(e.action()).isEqualTo(AppsInfo.QUIT_ACTION + ".result");
            assertThat(e.details().get("outcome")).isEqualTo("done");
        });

        onEdt(() -> {
            view.select(id);
            view.resetSelected();
            return null;
        });
        awaitStatus(view, v -> v.lastResult().map(r -> r.action().equals(AppsInfo.RESET_ACTION)).orElse(false));
        assertThat(onEdt(view::statusText)).startsWith("Test App was reset.");
        assertThat(settingsDir).doesNotExist();
        assertThat(engine.backups(running.entry())).hasSize(1);
    }
}
