package com.dframework.apps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs the engine for real, on a throwaway app: a desktop file in a
 * temporary home folder, and a script that loops until it's asked to quit.
 * Nothing outside the temporary folder is touched, and only the test's own
 * processes are signalled.
 */
class AppManagerTest {

    @TempDir
    Path root;

    private final String name = "dfw-test-app-" + UUID.randomUUID().toString().substring(0, 8);
    private Path home;
    private AppManager engine;
    private DesktopEntry entry;

    @BeforeEach
    void installTheTestApp() throws Exception {
        assumeTrue(AppManager.isSupported() && !AppManager.isWindows(), "runs a shell script: needs Linux, ps and kill");
        home = root.resolve("home");
        Path bin = Files.createDirectories(root.resolve("bin"));
        Path script = bin.resolve(name);
        Files.writeString(script, "#!/bin/sh\ntrap 'exit 0' TERM\nwhile :; do sleep 0.2; done\n");
        Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
        Path apps = Files.createDirectories(home.resolve(".local/share/applications"));
        Files.writeString(apps.resolve(name + ".desktop"), String.join("\n", "[Desktop Entry]", "Type=Application",
                "Name=Test App", "Exec=" + script, ""));

        Map<String, String> env = new HashMap<>();
        env.put("PATH", System.getenv().getOrDefault("PATH", "/usr/bin:/bin"));
        env.put("XDG_DATA_HOME", home.resolve(".local/share").toString());
        env.put("XDG_DATA_DIRS", Files.createDirectories(root.resolve("nothing")).toString());
        long uid = ((Number) Files.getAttribute(Path.of("/proc/self"), "unix:uid")).longValue();
        engine = new AppManager(home, env, uid, ProcessHandle.current().pid(), Clock.systemUTC());
        entry = testApp(engine.snapshot(AppManager.QUIET));
    }

    @AfterEach
    void endAnyLeftOver() {
        ProcessHandle.allProcesses().filter(p -> p.info().commandLine().orElse("").contains(name))
                .forEach(ProcessHandle::destroyForcibly);
    }

    private App testAppIn(AppManager.Snapshot snapshot) {
        return snapshot.apps().stream().filter(a -> a.entry().id().equals(name + ".desktop")).findFirst().orElseThrow();
    }

    private DesktopEntry testApp(AppManager.Snapshot snapshot) {
        return testAppIn(snapshot).entry();
    }

    /** Lists again until the test app is as wanted, for up to five seconds. */
    private App await(Predicate<App> wanted) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        App app = testAppIn(engine.snapshot(AppManager.QUIET));
        while (!wanted.test(app) && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
            app = testAppIn(engine.snapshot(AppManager.QUIET));
        }
        return app;
    }

    private App launched() throws InterruptedException {
        AppManager.Result result = engine.launch(entry, AppManager.QUIET);
        assertThat(result.succeeded()).as(result.summary()).isTrue();
        App app = await(App::isRunning);
        assertThat(app.isRunning()).as("it started").isTrue();
        return app;
    }

    @Test
    void launchesFindsAndQuitsItPolitelyOrByForce() throws Exception {
        App app = launched();
        assertThat(app.state()).isEqualTo(App.State.RUNNING);
        assertThat(app.own()).hasSize(1);
        assertThat(app.own().get(0).args()).contains(name);

        AppManager.Result quit = engine.quit(app, AppManager.QUIET);
        assertThat(quit.succeeded()).as(quit.summary()).isTrue();
        assertThat(quit.steps()).extracting(AppManager.Step::display)
                .contains("kill -TERM " + app.own().get(0).pid());
        assertThat(AppsReport.resultDetails(quit)).containsEntry("outcome", "done").containsEntry("commands", 2);
        assertThat(AppsReport.stepDetails(app.name(), quit.steps().get(1))).containsEntry("command",
                "kill -TERM " + app.own().get(0).pid()).containsEntry("purpose", "Ask it to quit")
                .containsEntry("outcome", "ok").containsEntry("exitCode", 0);
        assertThat(await(a -> !a.isRunning()).isRunning()).isFalse();

        App again = launched();
        AppManager.Result force = engine.forceQuit(again, AppManager.QUIET);
        assertThat(force.succeeded()).as(force.summary()).isTrue();
        assertThat(force.steps()).extracting(AppManager.Step::display)
                .contains("kill -KILL " + again.own().get(0).pid());
    }

    @Test
    void seesAStoppedAppAndResumesItOrWakesItToQuit() throws Exception {
        App app = launched();
        long pid = app.own().get(0).pid();
        new ProcessBuilder("kill", "-STOP", Long.toString(pid)).start().waitFor();
        App stopped = await(a -> a.state() == App.State.STOPPED);
        assertThat(stopped.state()).isEqualTo(App.State.STOPPED);

        AppManager.Result resume = engine.resume(stopped, AppManager.QUIET);
        assertThat(resume.succeeded()).as(resume.summary()).isTrue();
        assertThat(await(a -> a.state() == App.State.RUNNING).state()).isEqualTo(App.State.RUNNING);

        new ProcessBuilder("kill", "-STOP", Long.toString(pid)).start().waitFor();
        AppManager.Result quit = engine.quit(await(a -> a.state() == App.State.STOPPED), AppManager.QUIET);
        assertThat(quit.succeeded()).as("a stopped app is woken so it can quit: " + quit.summary()).isTrue();
        assertThat(quit.steps()).extracting(AppManager.Step::display).contains("kill -CONT " + pid);
    }

    @Test
    void restartsIt() throws Exception {
        App app = launched();
        long before = app.own().get(0).pid();
        AppManager.Result restart = engine.restart(app, AppManager.QUIET);
        assertThat(restart.succeeded()).as(restart.summary()).isTrue();
        App after = await(a -> a.isRunning() && a.own().get(0).pid() != before);
        assertThat(after.own().get(0).pid()).isNotEqualTo(before);
        engine.quit(after, AppManager.QUIET);
    }

    @Test
    void resetMovesItsDataAsideAndRestorePutsItBack() throws Exception {
        Path settings = Files.createDirectories(home.resolve(".config").resolve(name));
        Files.writeString(settings.resolve("settings.ini"), "colour=blue\n");

        App running = launched();
        List<AppData.Item> items = engine.findData(entry, AppManager.QUIET).items().stream()
                .filter(i -> i.kind() != AppData.Kind.DCONF).toList();
        assertThat(items).extracting(AppData.Item::location).containsExactly(settings.toString());
        AppManager.Result refused = engine.reset(running, items, AppManager.QUIET);
        assertThat(refused.succeeded()).isFalse();
        assertThat(refused.summary()).startsWith("Quit Test App first");
        assertThat(settings).exists();

        engine.quit(running, AppManager.QUIET);
        App quitApp = await(a -> !a.isRunning());
        AppManager.Result reset = engine.reset(quitApp, items, AppManager.QUIET);
        assertThat(reset.succeeded()).as(reset.summary()).isTrue();
        assertThat(settings).doesNotExist();
        ResetBackup backup = reset.backup().orElseThrow();
        assertThat(backup.folder().resolve("1-config-" + name).resolve("settings.ini")).hasContent("colour=blue");
        assertThat(engine.backups(entry)).hasSize(1);

        Files.createDirectories(settings);   // the app made new settings since
        Files.writeString(settings.resolve("settings.ini"), "colour=red\n");
        AppManager.Result restore = engine.restore(quitApp, engine.backups(entry).get(0), AppManager.QUIET);
        assertThat(restore.succeeded()).as(restore.summary()).isTrue();
        assertThat(settings.resolve("settings.ini")).hasContent("colour=blue");
        ResetBackup kept = restore.backup().orElseThrow();
        assertThat(kept.folder().resolve("1-config-" + name).resolve("settings.ini")).as("the newer ones are kept")
                .hasContent("colour=red");
        assertThat(engine.backups(entry)).as("the restored backup is no longer offered; the kept one is")
                .extracting(ResetBackup::folder).containsExactly(kept.folder());
    }

    @Test
    void neverSignalsAProcessIdThatNowBelongsToSomethingElse() {
        long self = ProcessHandle.current().pid();
        App stale = new App(entry, List.of(new Proc(self, 1, "S", 1, 0, 1, "/usr/bin/" + name)), List.of(self),
                List.of());
        AppManager.Result result = engine.forceQuit(stale, AppManager.QUIET);
        assertThat(result.summary()).isEqualTo("Test App had already closed.");
        assertThat(result.steps()).extracting(AppManager.Step::display).noneMatch(d -> d.startsWith("kill"));
    }

    @Test
    void refusesToQuitTheDesktopOrStopItsServices() {
        App shell = new App(entry, List.of(new Proc(1, 0, "S", 1, 0, 1, "/usr/bin/gnome-shell")), List.of(1L),
                List.of());
        AppManager.Result quit = engine.forceQuit(shell, AppManager.QUIET);
        assertThat(quit.succeeded()).isFalse();
        assertThat(quit.steps()).isEmpty();

        AppManager.Result stop = engine.service(AppManager.ServiceAction.STOP,
                new Service("dbus.service", "loaded", "active", "running", "D-Bus User Message Bus"), AppManager.QUIET);
        assertThat(stop.succeeded()).isFalse();
        assertThat(stop.steps()).isEmpty();
    }
}
