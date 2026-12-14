package com.dframework.apps;

import static com.dframework.apps.ParsingTest.entry;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

class AppMatcherTest {

    /** Programs resolve as they did on a real machine: google-chrome is a script beside chrome. */
    private final AppMatcher matcher = new AppMatcher(program -> switch (program) {
        case "google-chrome-stable", "/usr/bin/google-chrome-stable" -> Optional.of(Path.of("/opt/google/chrome/google-chrome"));
        case "nautilus" -> Optional.of(Path.of("/usr/bin/nautilus"));
        case "gnome-terminal" -> Optional.of(Path.of("/usr/bin/gnome-terminal"));
        case "terminator" -> Optional.of(Path.of("/usr/bin/terminator"));
        default -> Optional.empty();
    });

    private static Proc proc(long pid, long ppid, String args) {
        return new Proc(pid, ppid, "Sl", 1000, 0.5, 600, args);
    }

    private static App app(List<App> apps, String id) {
        return apps.stream().filter(a -> a.entry().id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "this is how apps are found on Linux; Windows has WindowsApps")
    void matchesByProgramLauncherSuffixFolderAndScript() {
        List<DesktopEntry> entries = List.of(
                entry("org.gnome.Nautilus.desktop", "[Desktop Entry]", "Type=Application", "Name=Files",
                        "Exec=nautilus --new-window %U"),
                entry("org.gnome.Terminal.desktop", "[Desktop Entry]", "Type=Application", "Name=Terminal",
                        "Exec=gnome-terminal --window"),
                entry("google-chrome.desktop", "[Desktop Entry]", "Type=Application", "Name=Google Chrome",
                        "Exec=/usr/bin/google-chrome-stable %U"),
                entry("terminator.desktop", "[Desktop Entry]", "Type=Application", "Name=Terminator",
                        "Exec=terminator"));
        List<Proc> procs = List.of(
                proc(100, 1, "/usr/bin/nautilus --gapplication-service"),
                proc(200, 1, "/usr/libexec/gnome-terminal-server"),
                proc(201, 200, "bash"),
                proc(202, 201, "vim notes.txt"),
                proc(300, 1, "/opt/google/chrome/chrome"),
                proc(301, 300, "/opt/google/chrome/chrome --type=renderer"),
                proc(400, 1, "/usr/bin/python3 /usr/bin/terminator"),
                proc(500, 1, "/usr/bin/python3 /home/me/other.py"));

        List<App> apps = matcher.match(entries, procs, Map.of());

        assertThat(app(apps, "org.gnome.Nautilus.desktop").ownPids()).containsExactly(100L);
        App terminal = app(apps, "org.gnome.Terminal.desktop");
        assertThat(terminal.ownPids()).containsExactly(200L);
        assertThat(terminal.started()).extracting(Proc::pid).containsExactly(201L, 202L);
        assertThat(terminal.contains(202)).isTrue();
        App chrome = app(apps, "google-chrome.desktop");
        assertThat(chrome.ownPids()).containsExactly(300L, 301L);
        assertThat(chrome.roots()).containsExactly(300L);
        assertThat(app(apps, "terminator.desktop").ownPids()).as("a Python script").containsExactly(400L);
        assertThat(apps.stream().filter(a -> a.contains(500))).as("other Python programs aren't Terminator")
                .isEmpty();
    }

    @Test
    void anAppStartedInATerminalStillEndsWithIt() {
        List<DesktopEntry> entries = List.of(
                entry("org.gnome.Terminal.desktop", "[Desktop Entry]", "Type=Application", "Name=Terminal",
                        "Exec=gnome-terminal"),
                entry("org.gnome.Nautilus.desktop", "[Desktop Entry]", "Type=Application", "Name=Files",
                        "Exec=nautilus"));
        List<Proc> procs = List.of(proc(200, 1, "/usr/libexec/gnome-terminal-server"), proc(201, 200, "bash"),
                proc(300, 201, "/usr/bin/nautilus"), proc(301, 300, "/usr/bin/java -jar app-manager.jar"));

        List<App> apps = matcher.match(entries, procs, Map.of());

        App terminal = app(apps, "org.gnome.Terminal.desktop");
        assertThat(terminal.started()).as("Files is its own app").extracting(Proc::pid).containsExactly(201L);
        assertThat(terminal.contains(301)).as("but App Manager, started from Files, ends with the terminal").isTrue();
        assertThat(AppsReport.quitWarning(terminal, 301)).hasValueSatisfying(w ->
                assertThat(w).isEqualTo("App Manager itself is running inside Terminal, so it will close too."));
    }

    @Test
    void flatpaksOwnTheirWholeSandboxAndSnapsTheirFolder() {
        List<DesktopEntry> entries = List.of(
                entry("com.github.marktext.marktext.desktop", "[Desktop Entry]", "Type=Application", "Name=MarkText",
                        "Exec=/usr/bin/flatpak run com.github.marktext.marktext", "X-Flatpak=com.github.marktext.marktext"),
                entry("vivaldi_vivaldi-stable.desktop", "[Desktop Entry]", "Type=Application", "Name=Vivaldi",
                        "Exec=/snap/bin/vivaldi.vivaldi-stable %U", "X-SnapInstanceName=vivaldi"));
        List<Proc> procs = List.of(
                proc(10, 1, "bwrap --args 40 -- marktext"),
                proc(11, 10, "bwrap --args 41 -- marktext"),
                proc(12, 11, "/app/marktext/marktext"),
                proc(13, 12, "/app/marktext/marktext --type=zygote"),
                proc(20, 1, "/snap/vivaldi/534/opt/vivaldi/vivaldi"),
                proc(21, 20, "/snap/vivaldi/534/opt/vivaldi/vivaldi --type=renderer"));

        List<App> apps = matcher.match(entries, procs, Map.of(10L, "com.github.marktext.marktext",
                11L, "com.github.marktext.marktext"));

        App marktext = app(apps, "com.github.marktext.marktext.desktop");
        assertThat(marktext.ownPids()).containsExactlyInAnyOrder(10L, 11L, 12L, 13L);
        assertThat(AppManager.quitTargets(marktext, marktext.own())).as("the app, not the sandbox")
                .containsExactly(12L);
        assertThat(app(apps, "vivaldi_vivaldi-stable.desktop").ownPids()).containsExactly(20L, 21L);
    }

    @Test
    void theBestMatchWinsAndHiddenHelpersLose() {
        List<DesktopEntry> entries = List.of(
                entry("install-windows-support.desktop", "[Desktop Entry]", "Type=Application",
                        "Name=Windows App Support", "Exec=gnome-software --details=wine.desktop"),
                entry("code-url-handler.desktop", "[Desktop Entry]", "Type=Application", "Name=Code URL handler",
                        "Exec=code --open-url %U", "NoDisplay=true"),
                entry("org.gnome.Software.desktop", "[Desktop Entry]", "Type=Application", "Name=Software",
                        "Exec=gnome-software %U"),
                entry("code.desktop", "[Desktop Entry]", "Type=Application", "Name=Visual Studio Code",
                        "Exec=code %F"));
        List<App> apps = matcher.match(entries, List.of(proc(1, 0, "/usr/bin/gnome-software --gapplication-service"),
                proc(2, 0, "/usr/share/code/code")), Map.of());

        assertThat(app(apps, "org.gnome.Software.desktop").isRunning()).isTrue();
        assertThat(app(apps, "install-windows-support.desktop").isRunning()).isFalse();
        assertThat(app(apps, "code.desktop").isRunning()).isTrue();
        assertThat(app(apps, "code-url-handler.desktop").isRunning()).isFalse();
    }

    @Test
    void knowsStatesAndTheDesktopsOwnPrograms() {
        List<DesktopEntry> entries = List.of(
                entry("org.gnome.Shell.desktop", "[Desktop Entry]", "Type=Application", "Name=GNOME Shell",
                        "Exec=gnome-shell"),
                entry("org.gnome.Nautilus.desktop", "[Desktop Entry]", "Type=Application", "Name=Files",
                        "Exec=nautilus"));
        List<App> apps = matcher.match(entries, List.of(proc(1, 0, "/usr/bin/gnome-shell"),
                new Proc(2, 0, "T", 5000, 0, 60, "/usr/bin/nautilus")), Map.of());

        assertThat(app(apps, "org.gnome.Shell.desktop").isSessionCritical()).isTrue();
        App files = app(apps, "org.gnome.Nautilus.desktop");
        assertThat(files.isSessionCritical()).isFalse();
        assertThat(files.state()).isEqualTo(App.State.STOPPED);
        assertThat(AppsReport.summary(files)).isEqualTo("Stopped (frozen until resumed) · 5 MB · 1 process · for 1 min");
    }
}
