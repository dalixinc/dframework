package com.dframework.apps;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

class WindowsAppsTest {

    private static final String PKG = "C:\\Program Files\\WindowsApps\\";
    private static final String SKETCH = PKG + "Microsoft.ScreenSketch_11.2409.25.0_x64__8wekyb3d8bbwe";
    private static final String CALC = PKG + "Microsoft.WindowsCalculator_11.2410.0.0_x64__8wekyb3d8bbwe";
    private static final String CHROME = "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe";

    private static String p(long pid, long ppid, String state, long kb, String path, String title, String desc,
            String commandLine) {
        return String.join("\t", "P", Long.toString(pid), Long.toString(ppid), state, Long.toString(kb), "1.5",
                "3600", path, title, desc, commandLine) + "\r";
    }

    /** What the listing script prints, as a Windows 11 machine might: a BOM, CRLFs, quoted command lines. */
    private static final List<String> LISTING = List.of(
            "\uFEFF" + p(4000, 3900, "RW", 120_000, "C:\\Windows\\explorer.exe", "Downloads", "Windows Explorer",
                    "C:\\Windows\\explorer.exe"),
            p(5000, 900, "R", 40_000, SKETCH + "\\SnippingTool\\SnippingTool.exe", "", "",
                    "\"" + SKETCH + "\\SnippingTool\\SnippingTool.exe\" -ServerName:App"),
            p(5100, 900, "HW", 60_000, CALC + "\\CalculatorApp.exe", "Calculator", "Calculator",
                    "\"" + CALC + "\\CalculatorApp.exe\" -ServerName:App.AppXsm3pg4n7er43kdh1qp4e79f1j7am68r8.mca"),
            p(6000, 4000, "RW", 300_000, CHROME, "News - Google Chrome", "Google Chrome",
                    "\"" + CHROME + "\""),
            p(6001, 6000, "R", 200_000, CHROME, "", "", "\"" + CHROME + "\" --type=renderer"),
            p(6002, 6000, "R", 100_000, CHROME, "", "", "\"" + CHROME + "\" --type=gpu-process"),
            p(6100, 6000, "R", 150_000, "C:\\jdk\\bin\\java.exe", "", "", "C:\\jdk\\bin\\java.exe -jar dfw.jar"),
            p(7000, 4000, "RW", 5_000, "C:\\Windows\\System32\\cmd.exe", "Command Prompt", "Windows Command Processor",
                    "\"C:\\Windows\\system32\\cmd.exe\""),
            p(7100, 900, "R", 30_000, "C:\\Windows\\SystemApps\\MicrosoftWindows.Client.CBS_cw5n1h2txyewy\\"
                    + "TextInputHost.exe", "", "", "\"C:\\Windows\\SystemApps\\MicrosoftWindows.Client.CBS_"
                    + "cw5n1h2txyewy\\TextInputHost.exe\" -ServerName:InputApp"),
            p(800, 600, "R", 8_000, "", "", "", ""),
            "A\tMicrosoft.ScreenSketch_8wekyb3d8bbwe!App\tSnipping Tool\t" + SKETCH + "\r",
            "A\tMicrosoft.WindowsCalculator_8wekyb3d8bbwe!App\tCalculator\t" + CALC + "\r",
            "A\tMicrosoft.Windows.Photos_8wekyb3d8bbwe!App\tPhotos\t" + PKG + "Microsoft.Windows.Photos_2024.1_x64__8"
                    + "wekyb3d8bbwe\r",
            "S\tcbdhsvc_4f2a1\tRunning\tClipboard User Service_4f2a1\r",
            "S\tSpooler\tStopped\tPrint Spooler\r",
            "a warning PowerShell printed\r");

    private static App app(List<App> apps, String name) {
        return apps.stream().filter(a -> a.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void storeAppsOwnWhatRunsFromTheirPackage() {
        List<App> apps = WindowsApps.parse(LISTING, "C:\\Windows").apps();

        App sketch = app(apps, "Snipping Tool");
        assertThat(sketch.entry().kind()).isEqualTo(DesktopEntry.Kind.PACKAGED);
        assertThat(sketch.entry().packageFamily()).isEqualTo("Microsoft.ScreenSketch_8wekyb3d8bbwe");
        assertThat(sketch.entry().packageName()).isEqualTo("Microsoft.ScreenSketch");
        assertThat(sketch.ownPids()).as("running in the background, without a window").containsExactly(5000L);
        assertThat(AppsReport.kind(sketch.entry())).isEqualTo("Microsoft Store app (Microsoft.ScreenSketch_8wekyb3d8bbwe)");

        App calc = app(apps, "Calculator");
        assertThat(calc.state()).isEqualTo(App.State.NOT_RESPONDING);
        assertThat(AppsReport.state(calc.state())).isEqualTo("Not responding");

        assertThat(app(apps, "Photos").isRunning()).isFalse();
    }

    @Test
    void desktopProgramsAreWindowsWithEveryProcessOfTheirExecutable() {
        List<App> apps = WindowsApps.parse(LISTING, "C:\\Windows").apps();

        App chrome = app(apps, "Google Chrome");
        assertThat(chrome.entry().kind()).isEqualTo(DesktopEntry.Kind.PROGRAM);
        assertThat(chrome.entry().comment()).isEqualTo("News - Google Chrome");
        assertThat(chrome.ownPids()).containsExactly(6000L, 6001L, 6002L);
        assertThat(chrome.roots()).containsExactly(6000L);
        assertThat(chrome.memoryKb()).isEqualTo(600_000);
        assertThat(chrome.own().get(1).programName()).as("a quoted path is one word").isEqualTo("chrome.exe");
        assertThat(chrome.contains(6100)).as("a program it started ends with it").isTrue();
        assertThat(AppsReport.quitWarning(chrome, 6100)).hasValue(
                "App Manager itself is running inside Google Chrome, so it will close too.");
        assertThat(AppManager.quitTargets(chrome, chrome.own())).as("its window's process").containsExactly(6000L);

        assertThat(apps).extracting(App::name).as("Windows' own windows, helpers and windowless programs aren't apps")
                .containsExactlyInAnyOrder("Snipping Tool", "Calculator", "Photos", "Google Chrome");
    }

    @Test
    void theShellsHelpersComeFirstThenTheServices() {
        List<Service> services = WindowsApps.parse(LISTING, "C:\\Windows").services();

        assertThat(services).extracting(Service::unit).startsWith("explorer.exe", "TextInputHost.exe")
                .endsWith("cbdhsvc_4f2a1", "Spooler");
        Service explorer = services.get(0);
        assertThat(explorer.isShellHelper()).isTrue();
        assertThat(explorer.isRunning()).isTrue();
        assertThat(explorer.isSessionCritical()).as("restart, but never just stop").isTrue();
        assertThat(services.stream().filter(s -> s.unit().equals("SearchHost.exe")).findFirst().orElseThrow()
                .isRunning()).isFalse();
        Service spooler = services.get(services.size() - 1);
        assertThat(AppsReport.serviceState(spooler)).isEqualTo("Not running");
        assertThat(spooler.isShellHelper()).isFalse();
        assertThat(AppsReport.serviceWarning(AppManager.ServiceAction.RESTART, explorer)).hasValueSatisfying(w ->
                assertThat(w).startsWith("Restart Windows Explorer: the taskbar, desktop and file windows (explorer.exe)?"));
    }

    @Test
    void theCommandsAreWhatYouWouldType() {
        assertThat(WindowsApps.close(List.of(6000L, 6100L))).containsExactly("taskkill", "/PID", "6000", "/PID", "6100");
        assertThat(WindowsApps.forceKill(List.of(5000L))).containsExactly("taskkill", "/F", "/T", "/PID", "5000");
        DesktopEntry sketch = DesktopEntry.windowsPackage("Microsoft.ScreenSketch_8wekyb3d8bbwe!App", "Snipping Tool",
                SKETCH);
        assertThat(WindowsApps.launch(sketch)).last()
                .isEqualTo("Start-Process -FilePath 'shell:AppsFolder\\Microsoft.ScreenSketch_8wekyb3d8bbwe!App'");
        assertThat(WindowsApps.resetPackage("O'Brien.App")).last().asString()
                .startsWith("$k = Get-AppxPackage -Name 'O''Brien.App'; if (-not $k) { exit 2 };");
        assertThat(WindowsApps.serviceCommand(AppManager.ServiceAction.RESTART, "cbdhsvc_4f2a1")).last()
                .isEqualTo("Restart-Service -Name 'cbdhsvc_4f2a1' -Force -ErrorAction Stop");
        assertThat(WindowsApps.listCommand()).first().isEqualTo("powershell.exe");
        for (List<String> command : List.of(WindowsApps.listCommand(), WindowsApps.processCommand(),
                WindowsApps.resetPackage("X"), WindowsApps.start(CHROME))) {
            assertThat(String.join(" ", command)).as("Java can't pass double quotes to Windows reliably")
                    .doesNotContain("\"");
        }
    }

    @Test
    void windowsResetsAStoreAppAndExplainsWhyItCantResetAProgram() {
        App sketch = App.notRunning(DesktopEntry.windowsPackage("Microsoft.ScreenSketch_8wekyb3d8bbwe!App",
                "Snipping Tool", SKETCH));
        AppData.Item pkg = new AppData.Item(AppData.Kind.PACKAGE, "Microsoft.ScreenSketch", "Everything it stores");

        assertThat(AppsReport.resetIntro(sketch, List.of(pkg))).contains("There's no backup");
        assertThat(AppsReport.itemLabel(pkg)).isEqualTo("Everything it stores: Microsoft.ScreenSketch");
        App chrome = App.notRunning(DesktopEntry.windowsProgram(CHROME, "Google Chrome", ""));
        assertThat(AppsReport.nothingToReset(chrome)).startsWith("Windows can only reset Store apps.");
    }

    @Test
    @EnabledOnOs(value = OS.WINDOWS, disabledReason = "runs the real PowerShell listing")
    void theRealListingWorksHere() {
        AppManager.Snapshot snapshot = AppManager.forThisUser().snapshot(AppManager.QUIET);
        assertThat(snapshot.steps()).isNotEmpty().allSatisfy(step -> assertThat(step.succeeded())
                .as(step.display() + "\n" + String.join("\n", step.outcome().lines())).isTrue());
        assertThat(snapshot.services()).isNotEmpty();
    }
}
