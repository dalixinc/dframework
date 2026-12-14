package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.exec.CommandRunner.Outcome;
import com.dframework.os.Commander.Ending;
import com.dframework.os.Commander.Readiness;
import com.dframework.os.Commander.Result;

class CommanderTest {

    @TempDir
    Path folder;

    private final FakeComputer zorin = TestSystems.zorinComputer();

    private Operation bundled(String id) {
        return OperationLibrary.load(folder.resolve("none")).find(id).orElseThrow();
    }

    private static Choices typed(String name, String value) {
        return new Choices(Map.of(), Map.of(name, value));
    }

    /** Runs {@code id} on {@code computer}, whose program prints {@code lines} and ends with {@code exitCode}. */
    private Result run(FakeComputer computer, String id, Choices choices, int exitCode, String... lines) throws Exception {
        Operation operation = bundled(id);
        computer.outcomes.put(operation.program(), new Outcome(exitCode, 5, false, false, List.of(lines)));
        return new Commander(computer).run(operation, choices, Probe.Limits.USUAL);
    }

    // ---- whether it can run ---------------------------------------------------------------------

    @Test
    void saysWhyAnOperationCantRunHere() {
        Commander commander = new Commander(zorin);
        assertThat(commander.readiness(bundled("windows.disks.health")).reason())
                .isEqualTo("This is for Windows, and this computer runs Zorin OS 18.1.");
        assertThat(commander.readiness(bundled("linux.packages.pacman-updates")).reason())
                .isEqualTo("This is for arch systems, and this is Zorin OS 18.1.");
        zorin.links.clear();
        assertThat(new Commander(zorin).readiness(bundled("linux.services.running")).reason())
                .isEqualTo("This computer doesn't use systemd to run its services.");
    }

    @Test
    void suggestsHowToGetAMissingProgram() {
        assertThat(new Commander(zorin).readiness(bundled("linux.hardware.temperatures"))).isEqualTo(new Readiness(false,
                "Needs sensors, which this computer doesn't have. To get it: sudo apt install lm-sensors", "sudo apt install lm-sensors"));
        assertThat(new Commander(TestSystems.archComputer()).readiness(bundled("linux.hardware.temperatures")).suggest())
                .isEqualTo("sudo pacman -S lm_sensors");
        assertThat(new Commander(zorin).readiness(bundled("linux.services.running")).reason())
                .isEqualTo("Needs systemctl, which this computer doesn't have.");
    }

    @Test
    void neverRunsAnythingThatNeedsMoreRightsOrChangesTheSystem() throws Exception {
        Files.writeString(folder.resolve("mine.json"), """
                {"format": 1, "category": "Mine", "os": ["linux"], "operations": [
                  {"id": "mine.kill", "title": "T", "plain": "P", "risk": "changes-system", "command": ["echo", "x"]}]}""");
        Operation changes = OperationLibrary.load(folder).find("mine.kill").orElseThrow();
        zorin.programs.put("echo", List.of("x"));
        zorin.programs.put("iotop", List.of("x"));
        Commander commander = new Commander(zorin);
        for (Operation operation : List.of(changes, bundled("linux.disks.activity"))) {
            assertThat(commander.readiness(operation).ready()).isFalse();
            assertThatThrownBy(() -> commander.run(operation, Choices.DEFAULTS, Probe.Limits.USUAL)).isInstanceOf(IllegalStateException.class)
                    .hasMessage(commander.readiness(operation).reason());
        }
        assertThat(zorin.ran).as("not even started").isEmpty();
    }

    // ---- the command ----------------------------------------------------------------------------

    @Test
    void switchesChangeTheCommand() {
        Operation memory = bundled("linux.processes.memory");
        assertThat(memory.prepare(Choices.DEFAULTS).typed()).isEqualTo("ps -e -o pid,user:20,rss,pmem,comm --sort=-rss");
        assertThat(memory.prepare(new Choices(Map.of("everyone", false, "full", true), Map.of())).typed())
                .isEqualTo("ps x -o pid,user:20,rss,pmem,args --sort=-rss");
        assertThat(bundled("linux.apps.pacman").prepare(Choices.DEFAULTS).command()).as("off adds nothing")
                .containsExactly("pacman", "-Q");
        assertThat(bundled("linux.logs.service").prepare(new Choices(Map.of("yours", true), Map.of("service", "pipewire"))).command())
                .as("one switch, two words").startsWith("journalctl", "--user", "-u", "pipewire", "-r");
    }

    @Test
    void aTypedValueIsCheckedBeforeAnythingRuns() {
        Operation service = bundled("linux.services.one");
        zorin.programs.put("systemctl", List.of());
        assertThat(service.problem(Choices.DEFAULTS)).contains("Service: type something here.");
        for (String bad : List.of("--user", "a b", "$(reboot)", "")) {
            assertThatThrownBy(() -> new Commander(zorin).run(service, typed("service", bad), Probe.Limits.USUAL))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("Service: ");
        }
        assertThat(zorin.ran).isEmpty();
    }

    @Test
    void aScriptIsShownAsTypedButStopsAtTheFirstErrorAndComesBackAsCsv() {
        Operation.Prepared prepared = bundled("windows.disks.partitions").prepare(Choices.DEFAULTS);
        assertThat(prepared.typed()).isEqualTo("Get-Partition | Select-Object DiskNumber, PartitionNumber, DriveLetter, Type, Size");
        assertThat(prepared.command()).startsWith("powershell.exe", "-NoProfile", "-NonInteractive", "-Command");
        assertThat(prepared.command().getLast()).contains("$ErrorActionPreference = 'Stop'; ")
                .endsWith("Type, Size | ConvertTo-Csv -NoTypeInformation").doesNotContain("\"", "\n");
    }

    // ---- what comes back ------------------------------------------------------------------------

    @Test
    void topsSecondReadingIsTheOneThatCounts() throws Exception {
        Result result = run(zorin, "linux.processes.busiest", Choices.DEFAULTS, 0,
                "top - 00:00:12 up  1:28,  1 user,  load average: 1.61, 2.48, 2.46", "",
                "    PID USER      PR  NI    VIRT    RES    SHR S  %CPU  %MEM     TIME+ COMMAND",
                "      1 root      20   0   23184  14636   9612 S  99.0   0.1   0:01.79 systemd", "",
                "top - 00:00:14 up  1:28,  1 user,  load average: 1.61, 2.48, 2.46", "",
                "    PID USER      PR  NI    VIRT    RES    SHR S  %CPU  %MEM     TIME+ COMMAND",
                "      1 root      20   0   23184  14636   9612 S   0.0   0.1   0:01.79 systemd",
                "   6026 dale      20   0 1463.2g 487616 130048 R 110.5   2.2   8:12.01 Web Content");
        assertThat(result.ending()).isEqualTo(Ending.OK);
        assertThat(result.message()).isEqualTo("2 rows.");
        assertThat(result.table().orElseThrow().asText()).isEqualTo("""
                PID	User	State	CPU %	Memory %	CPU time	Program
                6026	dale	R	110.5	2.2	8:12.01	Web Content
                1	root	S	0.0	0.1	0:01.79	systemd
                """);
    }

    @Test
    void readsPowerShellsCsv() throws Exception {
        // A volume with no letter has the letter "nothing at all".
        Result volumes = run(TestSystems.windowsComputer(), "windows.disks.health", Choices.DEFAULTS, 0,
                "\"DriveLetter\",\"FileSystemLabel\",\"FileSystem\",\"Size\",\"SizeRemaining\",\"HealthStatus\",\"OperationalStatus\"",
                "\"\u0000\",\"Recovery\",\"NTFS\",\"681570304\",\"90000000\",\"Healthy\",\"OK\"",
                "\"Q\",\"VMs, \"\"old\"\"\",\"NTFS\",\"1000202039296\",\"13500000000\",\"Warning\",\"Full Repair Needed\"");
        assertThat(volumes.table().orElseThrow().asText()).contains("\n\tRecovery\tNTFS\t650.0 MB\t",
                "\nQ\tVMs, \"old\"\tNTFS\t931.5 GB\t12.6 GB\tWarning\tFull Repair Needed\n");

        Result events = run(TestSystems.windowsComputer(), "windows.logs.errors", Choices.DEFAULTS, 0,
                "\"When\",\"LevelDisplayName\",\"ProviderName\",\"Id\",\"Message\"",
                "\"2026-12-12 10:00:00\",\"Error\",\"Ntfs\",\"55\",\"Damage was found.", "", "The name is C:\"");
        assertThat(events.table().orElseThrow().rows()).as("a message with line ends in it is one row").singleElement()
                .satisfies(row -> assertThat(row.getLast().text()).isEqualTo("Damage was found. The name is C:"));
    }

    @Test
    void readsLsblksPairsWithGapsInThem() throws Exception {
        Result result = run(zorin, "linux.disks.drives", Choices.DEFAULTS, 0,
                "NAME=\"sda\" TYPE=\"disk\" SIZE=\"65032683520\" FSTYPE=\"\" LABEL=\"\" MOUNTPOINT=\"\" MODEL=\"VBOX HARDDISK\"",
                "NAME=\"sdb1\" TYPE=\"part\" SIZE=\"1024\" FSTYPE=\"ntfs\" LABEL=\"Caf\\xc3\\xa9\" MOUNTPOINT=\"/media/a b\" MODEL=\"\"");
        assertThat(result.table().orElseThrow().asText()).contains("sda\tdisk\t60.6 GB\t\t\t\tVBOX HARDDISK\n",
                "sdb1\tpart\t1.0 KB\tntfs\tCafé\t/media/a b\t\n");
    }

    @Test
    void readsArchsPackages() throws Exception {
        FakeComputer arch = TestSystems.archComputer();
        assertThat(run(arch, "linux.packages.pacman-updates", Choices.DEFAULTS, 0, "linux 6.12.1.arch1-1 -> 6.12.4.arch1-1",
                "mine 1.0-1 -> 1.1-1 [ignored]").table().orElseThrow().asText())
                .contains("linux\t6.12.1.arch1-1\t6.12.4.arch1-1\t\n", "mine\t1.0-1\t1.1-1\t[ignored]\n");
        assertThat(run(arch, "linux.packages.pacman-updates", Choices.DEFAULTS, 1)).as("pacman says 1 for none")
                .satisfies(none -> {
                    assertThat(none.ending()).isEqualTo(Ending.NOTHING_TO_SHOW);
                    assertThat(none.message()).startsWith("Nothing is waiting");
                });
        assertThat(run(arch, "linux.packages.pacman-updates", Choices.DEFAULTS, 1, "error: failed to initialize alpm library").ending())
                .as("but 1 with an error is an error").isEqualTo(Ending.FAILED);
    }

    @Test
    void linesThatDontFitTheTableAreCountedNotLost() throws Exception {
        Result result = run(zorin, "linux.disks.biggest", typed("folder", "/var"), 1, "100\t/var/lib",
                "du: cannot read directory '/var/x': Permission denied", "2048\t/var");
        assertThat(result.message()).isEqualTo("2 rows. 1 line doesn't fit the table: see the text.");
        assertThat(result.table().orElseThrow().rows().get(0).get(0).text()).as("biggest first").isEqualTo("2.0 MB");
        assertThat(result.text()).contains("cannot read directory");
    }

    @Test
    void outputThatIsntATableAfterAllIsShownAsText() throws Exception {
        Result result = run(zorin, "linux.processes.busiest", Choices.DEFAULTS, 0, "something else entirely");
        assertThat(result.ending()).isEqualTo(Ending.OK);
        assertThat(result.table()).isEmpty();
        assertThat(result.message()).isEqualTo("This didn't come back as the table expected, so here it is as text.");
    }

    // ---- when it goes wrong ---------------------------------------------------------------------

    @Test
    void recognisesNoEventsThroughPowerShellsLineWrapping() throws Exception {
        Result result = run(TestSystems.windowsComputer(), "windows.logs.corruption", Choices.DEFAULTS, 1,
                "Get-WinEvent : No events were found that match the specified selection criteria.",
                "    + FullyQualifiedErrorId : NoMatchingEvent", "   sFound,Microsoft.PowerShell.Commands.GetWinEventCommand");
        assertThat(result.ending()).isEqualTo(Ending.NOTHING_TO_SHOW);
        assertThat(result.message()).isEqualTo("None. Windows hasn't logged any damage.");
    }

    @Test
    void aLogThatQuotesTheWordsForNothingIsStillALog() throws Exception {
        Result result = run(zorin, "linux.logs.errors", Choices.DEFAULTS, 0,
                "2026-12-13T22:35:45+00:00 zorin2026 app[12]: the log said -- No entries --");
        assertThat(result.ending()).isEqualTo(Ending.OK);
        assertThat(run(zorin, "linux.logs.errors", Choices.DEFAULTS, 0, "-- No entries --").message()).isEqualTo("No errors were logged.");
    }

    @Test
    void failuresAreInPlainWordsWithWhatToTry() throws Exception {
        assertThat(run(zorin, "linux.network.dns", Choices.DEFAULTS, 1, "Failed to get global data: Unit not found.").message())
                .isEqualTo("It didn't work (exit code 1). What it said is below. "
                        + "This works only where systemd-resolved runs. Try DNS settings file instead.");
        assertThat(run(TestSystems.windowsComputer(), "windows.disks.physical", Choices.DEFAULTS, 1, "Access is denied.").message())
                .startsWith("The system refused").endsWith("run it yourself as an administrator.");
        assertThat(run(TestSystems.windowsComputer(), "windows.disks.physical", Choices.DEFAULTS, 1, "\"a\",\"b\"", "\"c\",\"d\"").table())
                .as("an error is never shown as a table").isEmpty();
    }

    @Test
    void aStoppedServiceIsAnAnswerAndAMissingOneSaysSo() throws Exception {
        assertThat(run(zorin, "linux.services.one", typed("service", "cups"), 3, "○ cups.service", "Active: inactive (dead)").ending())
                .isEqualTo(Ending.OK);
        assertThat(run(zorin, "linux.services.one", typed("service", "cupz"), 4, "Unit cupz.service could not be found.").message())
                .isEqualTo("There's no service with that name here.");
    }

    @Test
    void saysWhenItWasCutShort() throws Exception {
        Operation tree = bundled("linux.processes.tree");
        zorin.outcomes.put("ps", new Outcome(143, 5, false, true, List.of("a", "b")));
        assertThat(new Commander(zorin).run(tree, Choices.DEFAULTS, Probe.Limits.USUAL).message()).isEqualTo("2 lines. Only the first 2 lines are shown.");

        zorin.outcomes.put("ps", new Outcome(143, 30_000, true, false, List.of("a")));
        Result late = new Commander(zorin).run(tree, Choices.DEFAULTS, new Probe.Limits(10, 30));
        assertThat(late.ending()).isEqualTo(Ending.TIMED_OUT);
        assertThat(late.message()).startsWith("It was still going after 30 seconds, so it was stopped.");
    }

    /** Runs one of the user's own, saying yes when asked. */
    private static Result confirmed(Commander commander, Operation operation, Probe.Limits limits) throws InterruptedException {
        return commander.run(operation, Choices.DEFAULTS, commander.confirmation(operation, Choices.DEFAULTS).orElse(null), limits);
    }

    @Test
    void reallyRunsAndStopsACommand() throws Exception {
        Commander commander = new Commander();
        assumeTrue(commander.os().isLinux());
        Files.writeString(folder.resolve("mine.json"), """
                {"format": 1, "category": "Mine", "os": ["linux"], "operations": [
                  {"id": "mine.echo", "title": "T", "plain": "P", "risk": "read-only", "command": ["echo", "$(id) é"]},
                  {"id": "mine.sleep", "title": "T", "plain": "P", "risk": "read-only", "command": ["sleep", "30"]}]}""");
        OperationLibrary library = OperationLibrary.load(folder);
        assertThat(confirmed(commander, library.find("mine.echo").orElseThrow(), Probe.Limits.USUAL).text()).as("no shell").isEqualTo("$(id) é");

        Thread stopper = new Thread(() -> {
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                return;
            }
            commander.stop();
        });
        stopper.start();
        assertThat(confirmed(commander, library.find("mine.sleep").orElseThrow(), Probe.Limits.USUAL).ending()).isEqualTo(Ending.STOPPED);
        assertThat(confirmed(commander, library.find("mine.sleep").orElseThrow(), new Probe.Limits(10, 1)).ending())
                .isEqualTo(Ending.TIMED_OUT);
    }
}
