package com.dframework.os.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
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
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.os.Choices;
import com.dframework.os.Commander;
import com.dframework.os.Fact;
import com.dframework.os.OperatingSystem;
import com.dframework.os.OsInfo;
import com.dframework.os.OperationMenu;
import com.dframework.os.OperationsReport;
import com.dframework.os.OsSettings;
import com.dframework.os.Safety;
import com.dframework.os.PastRun;
import com.dframework.os.Probe;
import com.dframework.os.RunHistory;

class OsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/os-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

    @TempDir
    Path folder;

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
            OsPlugin plugin = new OsPlugin(TinyComputer::new, folder);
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

    // ---- operations -----------------------------------------------------------------------------

    /** The Operations tab, once it has read the files, showing {@code id}. */
    private OperationsPane showing(OsView view, String id) throws Exception {
        onUi(view::showOperations);
        settle(view);
        onUi(() -> view.operations().select(id));
        return view.operations();
    }

    private static void settle(OsView view) throws Exception {
        boolean[] busy = {true};
        for (int i = 0; i < 1000 && busy[0]; i++) {
            Thread.sleep(10);
            onUi(() -> busy[0] = view.operations().isBusy());
        }
        assertThat(busy[0]).isFalse();
    }

    @Test
    void showsAResultAsATableThatSortsAndFiltersAndAsText() throws Exception {
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "linux.processes.memory");
        assertThat(pane.canRun()).isTrue();
        assertThat(view.commandShown()).isEqualTo("ps -e -o pid,user:20,rss,pmem,comm --sort=-rss");
        onUi(pane::flipFirstSwitch);
        assertThat(view.commandShown()).as("under the hood follows the switches").startsWith("ps x -o");

        onUi(view::runOperation);
        settle(view);
        List<String> copied = new ArrayList<>();
        onUi(() -> {
            assertThat(pane.statusText()).isEqualTo("Using the most memory: 3 rows.");
            assertThat(pane.table().getItems()).hasSize(3);
            pane.copyTo(copied::add);
            pane.setAsText(true);
            assertThat(pane.shownText()).startsWith("    PID USER");
            pane.copyTo(copied::add);
        });
        assertThat(copied.get(0)).startsWith("PID\tUser\tMemory\tMemory %\tProgram\n8931\tdale\t2.0 GB\t9.4\tjava\n");
        assertThat(copied.get(1)).startsWith("    PID USER");
        assertThat(audit.recent(OsInfo.ID)).filteredOn(e -> e.action().equals(OsInfo.RUN_ACTION)).singleElement()
                .satisfies(e -> assertThat(e.details()).containsEntry("operation", "linux.processes.memory")
                        .containsEntry("outcome", "ok").containsEntry("command", "ps x -o pid,user:20,rss,pmem,comm --sort=-rss"));

        showing(view, "linux.hardware.memory");
        onUi(view::runOperation);
        settle(view);
        onUi(() -> assertThat(pane.shownText()).as("no table: text").contains("Mem:    20Gi"));
    }

    @Test
    void aGreyOperationSaysWhyAndCantBeRun() throws Exception {
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "linux.hardware.temperatures");
        onUi(() -> {
            assertThat(pane.canRun()).isFalse();
            assertThat(pane.statusText()).isEqualTo(
                    "Needs sensors, which this computer doesn't have. To get it: sudo pacman -S lm_sensors");
            view.runOperation();
            assertThat(pane.isBusy()).isFalse();
        });
        assertThat(audit.recent(OsInfo.ID)).noneMatch(e -> e.action().equals(OsInfo.RUN_ACTION));
    }

    @Test
    void aTypedValueIsCheckedFirstAndStillThereOnComingBack() throws Exception {
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "linux.processes.find");
        onUi(() -> {
            pane.type("--full");
            view.runOperation();
            assertThat(pane.statusText()).isEqualTo("Name: it can't begin with a hyphen.");
            assertThat(pane.isBusy()).isFalse();
            assertThat(view.commandShown()).isEmpty();
            pane.type("java");
            assertThat(view.commandShown()).isEqualTo("pgrep -l -i java");
            pane.select("linux.hardware.memory");
            pane.select("linux.processes.find");
            assertThat(view.commandShown()).isEqualTo("pgrep -l -i java");
        });
    }

    @Test
    void mistakesInTheUsersOwnFilesAreShown() throws Exception {
        Files.createDirectories(OsInfo.operationsFolder(folder));
        Files.writeString(OsInfo.operationsFolder(folder).resolve("mine.json"), "{\"format\": 1,, }");
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "linux.hardware.memory");
        onUi(() -> assertThat(pane.shownText()).contains("press Reload", "mine.json: Line 1, character 14:"));
    }

    // ---- history and settings --------------------------------------------------------------------

    private static void settleHistory(OsView view) throws Exception {
        boolean[] busy = {true};
        for (int i = 0; i < 1000 && busy[0]; i++) {
            Thread.sleep(10);
            onUi(() -> busy[0] = view.history().isBusy() || view.operations().isBusy());
        }
        assertThat(busy[0]).isFalse();
    }

    @Test
    void anEarlierRunCanBeRunAgainWithItsChoices() throws Exception {
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "linux.processes.memory");
        onUi(pane::flipFirstSwitch);
        onUi(view::runOperation);
        settle(view);
        onUi(pane::flipFirstSwitch);
        onUi(view::showHistory);
        settleHistory(view);
        onUi(() -> {
            assertThat(view.history().runs()).singleElement()
                    .satisfies(run -> assertThat(run.title()).isEqualTo("Using the most memory"));
            assertThat(view.commandShown()).startsWith("ps x -o");
            assertThat(view.history().canRunAgain()).isTrue();
            view.history().runAgain();
            assertThat(view.isOnOperations()).isTrue();
        });
        settle(view);
        onUi(() -> assertThat(view.commandShown()).as("the switch is as it was then").startsWith("ps x -o"));
        onUi(view::showHistory);
        settleHistory(view);
        onUi(() -> assertThat(view.history().runs()).hasSize(2));
        assertThat(audit.recent(OsInfo.ID)).filteredOn(e -> e.action().equals(OsInfo.RUN_ACTION)).hasSize(2);
    }

    @Test
    void aRunFromAnotherSystemCantBeRunAgain() throws Exception {
        new RunHistory(OsInfo.historyFile(folder)).add(new PastRun(Instant.now(), "windows.disks.health", "Health", Choices.DEFAULTS,
                "powershell x", "Windows 11", OperatingSystem.Family.WINDOWS, Commander.Ending.OK, 0, 5), 10);
        OsView view = lookedAt();
        onUi(view::showHistory);
        settleHistory(view);
        onUi(() -> {
            assertThat(view.history().canRunAgain()).isFalse();
            assertThat(view.history().statusText()).isEqualTo("This was run on Windows 11, so it can't be run again here.");
            view.history().runAgain();
            assertThat(view.isOnOperations()).isFalse();
        });
    }

    @Test
    void clearingAsksFirstAndLeavesTheAuditLog() throws Exception {
        OsView view = lookedAt();
        showing(view, "linux.hardware.memory");
        onUi(view::runOperation);
        settle(view);
        int audited = audit.recent(OsInfo.ID).size();
        onUi(view::showHistory);
        settleHistory(view);
        onUi(() -> {
            view.history().confirm = () -> false;
            view.history().clear();
            assertThat(view.history().runs()).hasSize(1);
            view.history().confirm = () -> true;
            view.history().clear();
        });
        settleHistory(view);
        onUi(() -> assertThat(view.history().runs()).isEmpty());
        assertThat(OsInfo.historyFile(folder)).doesNotExist();
        assertThat(audit.recent(OsInfo.ID)).hasSize(audited);
    }

    /** One of the user's own that changes the system, and one that looks, run with a program the tiny computer has. */
    private void writeMine() throws Exception {
        Files.createDirectories(OsInfo.operationsFolder(folder));
        Files.writeString(OsInfo.operationsFolder(folder).resolve("mine.json"), """
                {"format": 1, "category": "Mine", "os": ["linux"], "operations": [
                  {"id": "mine.change", "title": "Change", "plain": "P", "risk": "changes-system", "command": ["free", "--change"]},
                  {"id": "mine.look", "title": "Look", "plain": "P", "risk": "read-only", "command": ["free", "--look"]},
                  {"id": "mine.rm", "title": "Sly", "plain": "P", "risk": "read-only", "command": ["rm", "-rf", "/x"]}]}""");
    }

    private long runs() {
        return audit.recent(OsInfo.ID).stream().filter(e -> e.action().equals(OsInfo.RUN_ACTION)).count();
    }

    @Test
    void aChangeIsAskedAboutEveryTimeEvenFromTheHistory() throws Exception {
        writeMine();
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "mine.change");
        List<String> asked = new ArrayList<>();
        onUi(() -> {
            assertThat(pane.canRun()).as("only looking").isFalse();
            assertThat(pane.statusText()).contains("set to only look");
            view.settings().level().setValue(Safety.Level.ASK);
            view.showHistory();
        });
        settleHistory(view);
        showing(view, "mine.change");
        onUi(() -> {
            assertThat(pane.canRun()).isTrue();
            pane.confirm = question -> !asked.add(OperationsReport.confirmCommand(question));
            view.runOperation();
            assertThat(pane.statusText()).isEqualTo("Not run.");
            assertThat(pane.isBusy()).isFalse();
        });
        assertThat(runs()).isZero();
        onUi(() -> {
            pane.confirm = question -> asked.add(OperationsReport.confirmCommand(question));
            view.runOperation();
        });
        settle(view);
        assertThat(runs()).isEqualTo(1);
        onUi(view::showHistory);
        settleHistory(view);
        onUi(() -> {
            pane.confirm = question -> !asked.add(OperationsReport.confirmCommand(question));
            view.history().runAgain();
        });
        settle(view);
        assertThat(runs()).as("the history asked, and the answer was no").isEqualTo(1);
        assertThat(asked).containsExactly("free --change", "free --change", "free --change");
    }

    @Test
    void aHomeMadeOneIsAskedAboutOnceAndOneThatLiesIsRefused() throws Exception {
        writeMine();
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "mine.look");
        List<String> asked = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            onUi(() -> {
                pane.confirm = question -> asked.add(OperationsReport.confirmText(question));
                view.runOperation();
            });
            settle(view);
        }
        assertThat(runs()).isEqualTo(2);
        assertThat(asked).singleElement().asString().contains("mine.json");
        onUi(() -> {
            pane.select("mine.rm");
            assertThat(pane.canRun()).isFalse();
            assertThat(pane.statusText()).contains("says this is read-only, but it uses rm");
            view.runOperation();
            assertThat(pane.isBusy()).isFalse();
        });
        assertThat(runs()).isEqualTo(2);
    }

    @Test
    void theNeverRunListGreysWhatItNames() throws Exception {
        OsView view = lookedAt();
        OperationsPane pane = showing(view, "linux.hardware.memory");
        onUi(() -> {
            assertThat(pane.canRun()).isTrue();
            view.settings().never().setText("Hardwear");
            assertThat(view.settings().never().validateInput()).as("misspelt").isFalse();
            view.settings().never().setText("Hardware");
            assertThat(view.settings().never().validateInput()).isTrue();
            view.runOperation();   // before the menu has caught up
        });
        settle(view);
        assertThat(runs()).as("the engine checks for itself").isZero();
        onUi(view::showHistory);
        settleHistory(view);
        showing(view, "linux.hardware.memory");
        onUi(() -> {
            assertThat(pane.canRun()).isFalse();
            assertThat(pane.statusText()).contains("Never run");
        });
    }

    @Test
    void settingsAreSavedOnceTheyMakeSense() throws Exception {
        OsSettings saved = new OsSettings(settings.node("limits"));
        onUi(() -> {
            SettingsPane pane = new SettingsPane(saved, folder, () -> OperationMenu.NONE, () -> { });
            pane.field(OsSettings.Setting.SECONDS).setText("60");
            pane.field(OsSettings.Setting.SECONDS).setText("6000000");
            assertThat(saved.get(OsSettings.Setting.SECONDS)).isEqualTo(60);
            pane.reset();
            assertThat(pane.field(OsSettings.Setting.SECONDS).getText()).isEqualTo("180");
        });
        assertThat(settings.node("limits").get("limit.seconds", "nothing saved")).isEqualTo("nothing saved");
        assertThat(saved.get(OsSettings.Setting.SECONDS)).isEqualTo(180);
    }

    @Test
    void showsSettingsChangedElsewhere() throws Exception {
        OsSettings saved = new OsSettings(settings.node("limits"));
        onUi(() -> {
            SettingsPane pane = new SettingsPane(saved, folder, () -> OperationMenu.NONE, () -> { });
            settings.node("limits").put("safety.never", "Logs");   // as the Plugin Manager does
            pane.showCurrent();
            assertThat(pane.never().getText()).isEqualTo("Logs");
        });
        assertThat(settings.node("limits").get("limit.seconds", "nothing saved")).as("only shown, not saved").isEqualTo("nothing saved");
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
            return List.of("ps", "free", "pgrep").contains(program);
        }

        @Override
        public Space space(String path) {
            return new Space(0, 0, 0);
        }

        @Override
        public CommandRunner.Outcome run(List<String> command, Limits limits) {
            if (command.get(0).equals("ps")) {
                return new CommandRunner.Outcome(0, 7, false, false, List.of("    PID USER       RSS %MEM COMMAND",
                        "      9 root       900  0.1 init", "   8931 dale   2080944  9.4 java", "    100 dale     2048  0.2 bash"));
            }
            if (command.get(0).equals("free")) {
                return new CommandRunner.Outcome(0, 7, false, false, List.of("       total  used", "Mem:    20Gi  13Gi", "Swap:  2.0Gi  20Ki"));
            }
            return new CommandRunner.Outcome(0, 7, false, false,
                    List.of("CPU(s): 8", "Model name: Test CPU", "Core(s) per socket: 4", "Socket(s): 1"));
        }
    }
}
