package com.dframework.apps;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

/** The readers of desktop files, Exec lines, ps, flatpak ps and systemctl. */
class ParsingTest {

    static DesktopEntry entry(String id, String... lines) {
        return DesktopEntry.parse(id, Path.of("/usr/share/applications", id), List.of(lines)).orElseThrow();
    }

    @Test
    void readsADesktopEntryIgnoringTranslationsAndOtherGroups() {
        DesktopEntry e = entry("org.gnome.Nautilus.desktop",
                "# comment", "[Desktop Entry]", "Type=Application", "Name=Files", "Name[fr]=Fichiers",
                "Comment=Access and organise files", "Exec=nautilus --new-window %U", "Icon=org.gnome.Nautilus",
                "StartupWMClass=org.gnome.Nautilus", "", "[Desktop Action new-window]", "Name=New Window",
                "Exec=nautilus --new-window");
        assertThat(e.name()).isEqualTo("Files");
        assertThat(e.exec()).isEqualTo("nautilus --new-window %U");
        assertThat(e.arguments()).containsExactly("nautilus", "--new-window");
        assertThat(e.baseId()).isEqualTo("org.gnome.Nautilus");
        assertThat(e.kind()).isEqualTo(DesktopEntry.Kind.NATIVE);
        assertThat(e.noDisplay()).isFalse();
    }

    @Test
    void skipsWhatIsntAnApp() {
        assertThat(DesktopEntry.parse("x.desktop", Path.of("x"), List.of("[Desktop Entry]", "Type=Link",
                "Name=Site", "URL=https://example.com"))).isEmpty();
        assertThat(DesktopEntry.parse("x.desktop", Path.of("x"), List.of("[Desktop Entry]", "Type=Application",
                "Name=Gone", "Exec=gone", "Hidden=true"))).isEmpty();
        assertThat(DesktopEntry.parse("x.desktop", Path.of("x"), List.of("[Desktop Entry]", "Type=Application",
                "Name=No command"))).isEmpty();
    }

    @Test
    void knowsFlatpaksAndSnaps() {
        assertThat(entry("org.mozilla.firefox.desktop", "[Desktop Entry]", "Type=Application", "Name=Firefox",
                "Exec=/usr/bin/flatpak run --branch=stable --command=firefox org.mozilla.firefox @@u %u @@",
                "X-Flatpak=org.mozilla.firefox").kind()).isEqualTo(DesktopEntry.Kind.FLATPAK);
        DesktopEntry snap = entry("vivaldi_vivaldi-stable.desktop", "[Desktop Entry]", "Type=Application",
                "Name=Vivaldi", "Exec=env BAMF_DESKTOP_FILE_HINT=/var/lib/snapd/desktop/applications/vivaldi.desktop"
                        + " /snap/bin/vivaldi.vivaldi-stable %U");
        assertThat(snap.kind()).isEqualTo(DesktopEntry.Kind.SNAP);
        assertThat(snap.snapName()).isEqualTo("vivaldi");
    }

    @Test
    void splitsExecLinesAsTheSpecSays() {
        assertThat(DesktopExec.arguments("\"/opt/My App/run\" --name \"a \\\"b\\\" c\" %F 100%%"))
                .containsExactly("/opt/My App/run", "--name", "a \"b\" c", "100%");
        assertThat(DesktopExec.arguments("  code   --unity-launch  %F  ")).containsExactly("code", "--unity-launch");
        assertThat(DesktopExec.program(List.of("env", "GDK_BACKEND=x11", "-u", "X", "/snap/bin/code")))
                .isEqualTo("/snap/bin/code");
        assertThat(DesktopEntry.unescape("a\\sb\\\\c")).isEqualTo("a b\\c");
    }

    @Test
    void readsPsWithSpacesInCommandLines() {
        List<Proc> procs = Proc.parse(List.of(
                "   3983    3655 Sl   992264  0.0  254176 /usr/bin/gnome-software --gapplication-service",
                "   6274    6044 T    531204  1,5     120 /opt/My App/bin/app --type=renderer",
                "  12345       1 Z         0  0.0      10 [defunct]",
                "garbage line"));
        assertThat(procs).hasSize(3);
        assertThat(procs.get(0).programName()).isEqualTo("gnome-software");
        assertThat(procs.get(0).rssKb()).isEqualTo(992264);
        assertThat(procs.get(1).cpuPercent()).isEqualTo(1.5);
        assertThat(procs.get(1).isStopped()).isTrue();
        assertThat(procs.get(1).args()).isEqualTo("/opt/My App/bin/app --type=renderer");
        assertThat(procs.get(2).isZombie()).isTrue();
        assertThat(Proc.listCommand(1000)).containsExactly("ps", "-U", "1000", "-o",
                "pid=,ppid=,stat=,rss=,pcpu=,etimes=,args=");
    }

    @Test
    void readsFlatpakSandboxes() {
        assertThat(FlatpakInstances.parse(List.of("2654541\t2654557\tcom.github.marktext.marktext", "x y")))
                .containsEntry(2654541L, "com.github.marktext.marktext")
                .containsEntry(2654557L, "com.github.marktext.marktext")
                .hasSize(2);
    }

    @Test
    void readsServicesAndKnowsTheDesktopsOwn() {
        List<Service> services = Service.parse(List.of(
                "dbus.service                       loaded    active   running D-Bus User Message Bus",
                "dirmngr.service                    loaded    inactive dead    GnuPG network certificate management",
                "pipewire.service                   loaded    failed   failed  PipeWire Multimedia Service",
                "plasma-plasmashell.service         loaded    active   running KDE Plasma Workspace"));
        assertThat(services).extracting(Service::unit).containsExactly("dbus.service", "dirmngr.service",
                "pipewire.service", "plasma-plasmashell.service");
        assertThat(services.get(1).description()).isEqualTo("GnuPG network certificate management");
        assertThat(services.get(2).isFailed()).isTrue();
        assertThat(services.get(0).isSessionCritical()).isTrue();
        assertThat(services.get(2).isSessionCritical()).isFalse();
        assertThat(services.get(3).isSessionCritical()).as("restartable with a warning, never stopped").isTrue();
        assertThat(AppsReport.serviceState(services.get(2))).isEqualTo("Failed");
        assertThat(AppsReport.serviceState(services.get(1))).isEqualTo("Not running");
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "these are Linux's commands")
    void buildsCommandsWithoutAShell() {
        assertThat(AppCommands.kill(AppCommands.Signal.TERM, List.of(12L, 34L))).containsExactly("kill", "-TERM",
                "12", "34");
        DesktopEntry e = entry("org.gnome.Calendar.desktop", "[Desktop Entry]", "Type=Application",
                "Name=Calendar", "Exec=gnome-calendar --gapplication-service %U");
        assertThat(AppCommands.launch(e, true, true)).containsExactly("gio", "launch",
                "/usr/share/applications/org.gnome.Calendar.desktop");
        assertThat(AppCommands.launch(e, false, true)).containsExactly("gtk-launch", "org.gnome.Calendar");
        assertThat(AppCommands.launch(e, false, false)).containsExactly("setsid", "-f", "gnome-calendar",
                "--gapplication-service");
        assertThat(Service.logCommand("pipewire.service", 60)).containsExactly("journalctl", "--user", "-u",
                "pipewire.service", "-n", "60", "--no-pager", "-o", "cat");
        assertThat(AppCommands.move(Path.of("/a b"), Path.of("/c"))).containsExactly("mv", "-n", "-T", "/a b", "/c");
    }

    @Test
    void wordsThingsAsPeopleReadThem() {
        assertThat(AppsReport.memory(512)).isEqualTo("512 KB");
        assertThat(AppsReport.memory(348_160)).isEqualTo("340 MB");
        assertThat(AppsReport.memory(2_516_582)).isEqualTo("2.4 GB");
        assertThat(AppsReport.uptime(45)).isEqualTo("45 s");
        assertThat(AppsReport.uptime(3 * 3600 + 300)).isEqualTo("3 h 5 min");
        assertThat(AppsReport.uptime(5 * 86400)).isEqualTo("5 days");
    }
}
