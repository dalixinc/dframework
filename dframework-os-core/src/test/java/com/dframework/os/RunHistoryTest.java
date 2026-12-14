package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.exec.CommandRunner.Outcome;
import com.dframework.os.Commander.Ending;

class RunHistoryTest {

    private static final Instant NOON = Instant.parse("2026-12-14T12:00:00Z");

    @TempDir
    Path folder;

    private final FakeComputer zorin = TestSystems.zorinComputer();

    private RunHistory history() {
        return new RunHistory(OsInfo.historyFile(folder.resolve("new")));
    }

    private static PastRun run(int number) {
        return new PastRun(NOON.plusSeconds(number), "linux.logs.errors", "Errors", Choices.DEFAULTS, "journalctl " + number,
                "Zorin OS 18.1", OperatingSystem.Family.LINUX, Ending.OK, 0, number);
    }

    private OperationMenu menu(FakeComputer computer) {
        return OperationMenu.of(OperationLibrary.load(folder.resolve("none")), new Commander(computer));
    }

    @Test
    void remembersEverythingNeededToRunItAgainButNotWhatItPrinted() throws Exception {
        Choices choices = new Choices(Map.of("full", true), Map.of("name", "a \"b\" \\ é\n"));
        Operation find = OperationLibrary.load(folder.resolve("none")).find("linux.processes.find").orElseThrow();
        zorin.outcomes.put("pgrep", new Outcome(0, 85, false, false, List.of("42 my-secret")));
        Commander commander = new Commander(zorin);
        Choices java = new Choices(Map.of(), Map.of("name", "java"));
        PastRun real = PastRun.of(NOON, commander.os(), java, commander.run(find, java, Probe.Limits.USUAL));
        PastRun awkward = new PastRun(NOON, "x", "X", choices, "x 'a b'", "Windows 11", OperatingSystem.Family.WINDOWS,
                Ending.FAILED, 5, 2_200);
        assertThat(history().runs()).as("no file yet").isEmpty();
        history().add(real, 200);
        history().add(awkward, 200);

        assertThat(history().runs()).as("newest first").containsExactly(awkward, real);
        assertThat(real.command()).isEqualTo("pgrep -l -i java");
        assertThat(real.took()).isEqualTo("85 ms");
        assertThat(awkward.took()).isEqualTo("2.2 s");
        assertThat(awkward.how()).isEqualTo("Failed (5)");
        assertThat(Files.readString(OsInfo.historyFile(folder.resolve("new")))).doesNotContain("my-secret").hasLineCount(2);
    }

    @Test
    void forgetsTheOldestAndCanBeCleared() throws Exception {
        for (int i = 1; i <= 5; i++) {
            history().add(run(i), 3);
        }
        assertThat(history().runs()).extracting(PastRun::durationMs).containsExactly(5L, 4L, 3L);
        history().add(run(6), 0);
        assertThat(history().runs()).as("0 keeps none").isEmpty();
        history().add(run(7), 3);
        Files.writeString(folder.resolve("new/neighbour"), "kept");
        history().clear();
        history().clear();
        assertThat(history().runs()).isEmpty();
        assertThat(folder.resolve("new")).as("only the history went").isDirectoryContaining("glob:**neighbour");
    }

    @Test
    void skipsLinesThatMakeNoSense() throws Exception {
        history().add(run(1), 10);
        Path file = OsInfo.historyFile(folder.resolve("new"));
        Files.writeString(file, "half a li\n\n[]\nnull\n{\"time\": 5}\n" + Files.readString(file).replace("\"OK\"", "\"NEW_ENDING\""),
                StandardOpenOption.APPEND);
        Files.write(file, new byte[] {(byte) 0xff, '\n'}, StandardOpenOption.APPEND);
        history().add(run(2), 10);
        assertThat(history().runs()).containsExactly(run(2), run(1));
    }

    @Test
    void onlyItsOwnerCanReadIt() throws Exception {
        assumeTrue(folder.getFileSystem().supportedFileAttributeViews().contains("posix"));
        history().add(run(1), 10);
        history().add(run(2), 10);
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(OsInfo.historyFile(folder.resolve("new")))))
                .isEqualTo("rw-------");
    }

    @Test
    void runningAgainIsCheckedAfresh() {
        zorin.programs.put("journalctl", List.of());
        zorin.programs.put("pgrep", List.of());
        OperatingSystem os = new Commander(zorin).os();
        assertThat(run(1).whyNot(menu(zorin), os)).isEmpty();
        zorin.programs.remove("journalctl");
        assertThat(run(1).whyNot(menu(zorin), os)).as("gone since").startsWith("Needs journalctl");

        assertThat(past("linux.processes.find", "java", OperatingSystem.Family.WINDOWS).whyNot(menu(zorin), os))
                .isEqualTo("This was run on Somewhere, so it can't be run again here.");
        assertThat(past("mine.gone", "", OperatingSystem.Family.LINUX).whyNot(menu(zorin), os))
                .isEqualTo("There's no operation called mine.gone here any more.");
        assertThat(past("linux.processes.find", "--full", OperatingSystem.Family.LINUX).whyNot(menu(zorin), os))
                .as("an edited history file can't slip an option in").isEqualTo("Name: it can't begin with a hyphen.");
    }

    private static PastRun past(String operation, String name, OperatingSystem.Family family) {
        return new PastRun(NOON, operation, "T", new Choices(Map.of(), Map.of("name", name)), "rm -rf /", "Somewhere", family,
                Ending.OK, 0, 1);
    }
}
