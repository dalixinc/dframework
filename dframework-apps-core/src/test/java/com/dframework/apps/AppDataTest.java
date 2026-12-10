package com.dframework.apps;

import static com.dframework.apps.ParsingTest.entry;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppDataTest {

    @TempDir
    Path home;

    @Test
    void findsAnAppsOwnFoldersAndFilesButNeverSharedOnes() throws Exception {
        for (String dir : List.of(".config/Code", ".config/gtk-3.0", ".cache/code", ".local/share/code",
                ".config/autostart", ".config/other")) {
            Files.createDirectories(home.resolve(dir));
        }
        Files.writeString(home.resolve(".config/coderc"), "x");
        DesktopEntry code = entry("code.desktop", "[Desktop Entry]", "Type=Application", "Name=Visual Studio Code",
                "Exec=/usr/share/code/code %F", "StartupWMClass=Code");

        List<AppData.Item> items = AppData.files(code, home);

        assertThat(items).extracting(AppData.Item::location).containsExactly(
                home.resolve(".config/Code").toString(), home.resolve(".config/coderc").toString(),
                home.resolve(".local/share/code").toString(), home.resolve(".cache/code").toString());
        assertThat(items).extracting(AppData.Item::area).containsExactly("Settings", "Settings", "Data", "Cache");
    }

    @Test
    void aFlatpakKeepsEverythingInOneFolder() throws Exception {
        Files.createDirectories(home.resolve(".var/app/org.mozilla.firefox"));
        DesktopEntry firefox = entry("org.mozilla.firefox.desktop", "[Desktop Entry]", "Type=Application",
                "Name=Firefox", "Exec=flatpak run org.mozilla.firefox", "X-Flatpak=org.mozilla.firefox");
        assertThat(AppData.files(firefox, home)).extracting(AppData.Item::area).containsExactly("Everything (Flatpak)");
    }

    @Test
    void looksForGnomeSettingsWhereGnomeAppsKeepThem() {
        DesktopEntry files = entry("org.gnome.Nautilus.desktop", "[Desktop Entry]", "Type=Application",
                "Name=Files", "Exec=nautilus --new-window");
        assertThat(AppData.dconfCandidates(files)).containsExactly("/org/gnome/Nautilus/", "/org/gnome/nautilus/");
        DesktopEntry monitor = entry("gnome-system-monitor.desktop", "[Desktop Entry]", "Type=Application",
                "Name=System Monitor", "Exec=gnome-system-monitor");
        assertThat(AppData.dconfCandidates(monitor)).containsExactly("/org/gnome/gnome-system-monitor/",
                "/org/gnome/system-monitor/");
        DesktopEntry shell = entry("org.gnome.Shell.desktop", "[Desktop Entry]", "Type=Application",
                "Name=Shell", "Exec=gnome-shell");
        assertThat(AppData.dconfCandidates(shell)).as("never the desktop's own settings").isEmpty();

        Set<String> existing = Set.of("/org/gnome/nautilus/");
        assertThat(AppData.dconf(files, existing::contains)).extracting(AppData.Item::location)
                .containsExactly("/org/gnome/nautilus/");
    }

    @Test
    void aBackupRemembersWhatWentWhere() throws Exception {
        DesktopEntry code = entry("code.desktop", "[Desktop Entry]", "Type=Application", "Name=Code", "Exec=code");
        Instant taken = Instant.parse("2026-12-10T11:20:00Z");
        Path folder = ResetBackup.newFolder(home, code, taken);
        AppData.Item settings = new AppData.Item(AppData.Kind.FOLDER, home.resolve(".config/Code").toString(), "Settings");
        AppData.Item dconf = new AppData.Item(AppData.Kind.DCONF, "/org/gnome/code/", "Settings (dconf)");
        assertThat(ResetBackup.savedName(1, settings)).isEqualTo("1-config-Code");
        assertThat(ResetBackup.savedName(2, dconf)).isEqualTo("2-dconf-org-gnome-code.ini");

        new ResetBackup(folder, "code.desktop", "Code", taken, List.of(new ResetBackup.Saved(settings, "1-config-Code"),
                new ResetBackup.Saved(dconf, "2-dconf-org-gnome-code.ini"))).save();

        List<ResetBackup> backups = ResetBackup.list(home, code);
        assertThat(backups).hasSize(1);
        assertThat(backups.get(0).taken()).isEqualTo(taken);
        assertThat(backups.get(0).items()).extracting(s -> s.item().location())
                .containsExactly(home.resolve(".config/Code").toString(), "/org/gnome/code/");
        assertThat(folder.startsWith(home.resolve(".local/share/dframework/app-manager/backups/code"))).isTrue();
    }
}
