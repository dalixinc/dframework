package com.dframework.apps;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class AppsReportTest {

    private static Proc proc(long pid) {
        return new Proc(pid, 1, "S", 1000, 0, 10, "/usr/bin/thing");
    }

    @Test
    void findsTheAppThatOwnsAProcess() {
        DesktopEntry firefox = ParsingTest.entry("firefox.desktop", "[Desktop Entry]", "Type=Application", "Name=Firefox", "Exec=firefox");
        DesktopEntry editor = ParsingTest.entry("editor.desktop", "[Desktop Entry]", "Type=Application", "Name=Editor", "Exec=editor");
        App browser = new App(firefox, List.of(proc(100), proc(101)), List.of(100L), List.of(proc(150)), Set.of(160L));
        App text = new App(editor, List.of(proc(200)), List.of(200L), List.of());
        List<App> apps = List.of(App.notRunning(editor), browser, text);

        assertThat(AppsReport.owner(apps, 101)).contains(browser);
        assertThat(AppsReport.owner(apps, 150)).as("one it started").contains(browser);
        assertThat(AppsReport.owner(apps, 160)).as("further down its tree").contains(browser);
        assertThat(AppsReport.owner(apps, 200)).contains(text);
        assertThat(AppsReport.owner(apps, 999)).isEmpty();

        assertThat(AppsReport.ownerFound(browser, 101, "firefox"))
                .isEqualTo("Process 101 (firefox) belongs to Firefox.");
        assertThat(AppsReport.noOwner(999, null)).startsWith("Process 999 isn't part of an app");
    }

    @Test
    void readsTheProcessIdFromARequest() {
        assertThat(AppsReport.requestedPid(Map.of("pid", " 1234 "))).contains(1234L);
        assertThat(AppsReport.requestedPid(Map.of("pid", "-1"))).isEmpty();
        assertThat(AppsReport.requestedPid(Map.of("pid", "abc"))).isEmpty();
        assertThat(AppsReport.requestedPid(Map.of())).isEmpty();
    }
}
