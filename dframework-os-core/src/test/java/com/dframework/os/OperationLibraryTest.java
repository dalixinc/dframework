package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.dframework.os.Operation.Risk;
import com.dframework.os.OperatingSystem.Family;

class OperationLibraryTest {

    private static final Path RESOURCES = Path.of("src/main/resources/com/dframework/os/operations");

    @TempDir
    Path folder;

    private OperationLibrary bundled() {
        return OperationLibrary.load(folder.resolve("none"));
    }

    // ---- the bundled files ----------------------------------------------------------------------

    @Test
    void everyBundledFileIsListedAndEveryOperationInThemIsGood() throws Exception {
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            assertThat(OperationLibrary.bundled()).containsExactlyInAnyOrderElementsOf(files
                    .filter(file -> file.toString().endsWith(".json"))
                    .map(file -> RESOURCES.relativize(file).toString().replace('\\', '/')).toList());
        }
        assertThat(bundled().problems()).as("the reader is strict: ids, risks, explanations, placeholders").isEmpty();
        assertThat(bundled().operations()).hasSizeGreaterThan(80).noneMatch(Operation::yours);
    }

    @Test
    void everyCategoryInTheBriefHasSomethingOnZorinArchAndWindows() {
        for (OperatingSystem os : List.of(TestSystems.zorin(), TestSystems.arch(), TestSystems.windows())) {
            assertThat(bundled().byCategory(os).keySet()).as(os.name()).containsExactly("Installed apps", "Processes", "Services",
                    "Network and ports", "Disks", "Logs", "Users", "Packages", "Hardware");
        }
    }

    @Test
    void titlesInOneMenuAreAllDifferent() {
        for (OperatingSystem os : List.of(TestSystems.zorin(), TestSystems.arch(), TestSystems.windows())) {
            bundled().byCategory(os).forEach((category, operations) ->
                    assertThat(operations).as(os.name() + " " + category).extracting(Operation::title).doesNotHaveDuplicates());
        }
    }

    @Test
    void zorinGetsAptAndArchGetsPacman() {
        assertThat(ids(TestSystems.zorin())).contains("linux.packages.apt-updates").noneMatch(id -> id.contains("pacman"));
        assertThat(ids(TestSystems.arch())).contains("linux.packages.pacman-updates").noneMatch(id -> id.contains("apt"));
        assertThat(ids(TestSystems.windows())).allMatch(id -> id.startsWith("windows."));
    }

    private List<String> ids(OperatingSystem os) {
        return bundled().byCategory(os).values().stream().flatMap(List::stream).map(Operation::id).toList();
    }

    /** The risk in a file is only what its author says, so what we ship is checked against what it does. */
    @Test
    void nothingBundledChangesTheSystem() {
        // In PowerShell, what a command does to things is its first word.
        Pattern harmless = Pattern.compile("(Get|Where|Select|Sort|ForEach|Test|New|Start)-(\\w+)");
        Set<String> exceptions = Set.of("Start-Sleep");
        Set<String> programs = Set.of("dpkg-query", "apt-mark", "apt", "pacman", "flatpak", "snap", "top", "ps", "pgrep", "systemctl",
                "systemd-analyze", "ss", "ip", "resolvectl", "cat", "nmcli", "df", "lsblk", "findmnt", "du", "iotop", "journalctl",
                "who", "last", "id", "getent", "lscpu", "free", "vmstat", "lspci", "lsusb", "sensors", "ipconfig", "quser", "whoami",
                "systeminfo", "ls", "launchctl", "lsof", "ifconfig", "diskutil", "brew", "system_profiler");
        for (Operation operation : bundled().operations()) {
            assertThat(operation.risk()).as(operation.id())
                    .isEqualTo(operation.id().equals("linux.disks.activity") ? Risk.NEEDS_ELEVATION : Risk.READ_ONLY);
            String all = String.join(" ", operation.command())
                    + operation.options().stream().map(o -> " " + o.on() + o.off()).toList();
            if (operation.script()) {
                Pattern.compile("\\b([A-Z][a-z]+)-([A-Z]\\w+)").matcher(all.replace("Microsoft-Windows-Ntfs", "")).results()
                        .map(match -> match.group()).forEach(verb -> assertThat(harmless.matcher(verb).matches()
                                && (!verb.startsWith("Start-") || exceptions.contains(verb)) && !verb.startsWith("New-"))
                                .as(operation.id() + " uses " + verb).isTrue());
            } else {
                assertThat(programs).as(operation.id()).contains(operation.program());
                assertThat(all).as(operation.id()).doesNotContainPattern(
                        "\\b(install|remove|start|stop|restart|enable|disable|kill|vacuum|delete|set|hold|unhold|upgrade)\\b(?!ed)");
            }
        }
    }

    @Test
    void theFiveQDriveChecksAreHere() {
        assertThat(ids(TestSystems.windows())).contains("windows.processes.disk", "windows.processes.virtualbox",
                "windows.disks.which", "windows.disks.health", "windows.logs.corruption");
        Operation which = bundled().find("windows.disks.which").orElseThrow();
        assertThat(which.prepare(new Choices(Map.of(), Map.of("drive", "q:"))).typed())
                .startsWith("Get-Partition -DriveLetter 'Q' | Get-Disk ");
    }

    // ---- the user's own -------------------------------------------------------------------------

    private void write(String name, String text) throws Exception {
        Files.writeString(folder.resolve(name), text, StandardCharsets.UTF_8);
    }

    private static String file(String operations) {
        return "{\"format\": 1, \"category\": \"Mine\", \"os\": [\"linux\"], \"operations\": [" + operations + "]}";
    }

    private static String operation(String id, String more) {
        return "{\"id\": \"" + id + "\", \"title\": \"T\", \"plain\": \"P\", \"risk\": \"read-only\", " + more + "}";
    }

    @Test
    void theUsersOwnAreAddedAndCanReplaceBundledOnes() throws Exception {
        write("mine.json", file(operation("mine.date", "\"command\": [\"date\"]") + ","
                + operation("linux.hardware.memory", "\"command\": [\"free\", \"-g\"]")));
        write("notes.txt", "not an operation file");
        OperationLibrary library = OperationLibrary.load(folder);

        assertThat(library.problems()).isEmpty();
        assertThat(library.operations()).hasSize(bundled().operations().size() + 1);
        assertThat(library.find("linux.hardware.memory").orElseThrow()).satisfies(operation -> {
            assertThat(operation.command()).containsExactly("free", "-g");
            assertThat(operation.yours()).isTrue();
        });
        assertThat(library.byCategory(TestSystems.zorin()).keySet()).as("a new category goes last").last().isEqualTo("Mine");
    }

    @Test
    void aBrokenFileIsReportedAndTheRestCarryOn() throws Exception {
        write("a-broken.json", "{\"format\": 1,\n \"category\" \"Mine\"}");
        Files.write(folder.resolve("b-binary.json"), new byte[] {(byte) 0xff, (byte) 0xfe, 0, 1});
        write("c-half.json", file(operation("mine.bad", "\"comand\": [\"date\"]") + ","
                + operation("mine.good", "\"command\": [\"date\"]")));
        write("d-again.json", file(operation("mine.good", "\"command\": [\"uptime\"]")));
        OperationLibrary library = OperationLibrary.load(folder);

        assertThat(library.problems()).containsExactly(
                "a-broken.json: Line 2, character 13: expected a : after \"category\"",
                "b-binary.json: it isn't saved as UTF-8 text",
                "c-half.json: mine.bad: it needs either \"command\" or \"powershell\"",
                "d-again.json: mine.good: c-half.json already has one with this id");
        assertThat(library.find("mine.good").orElseThrow().command()).containsExactly("date");
        assertThat(library.operations()).hasSize(bundled().operations().size() + 1);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "`\"command\": [\"date\"], \"colour\": 1`                  | \"colour\" isn't a name OS Commander knows",
            "`\"command\": [\"sudo\", \"dmesg\"]`                      | OS Commander never asks for administrator rights. Leave out sudo and say \"risk\": \"needs-elevation\"",
            "`\"command\": [\"/usr/bin/sudo\", \"dmesg\"]`             | OS Commander never asks for administrator rights. Leave out sudo and say \"risk\": \"needs-elevation\"",
            "`\"command\": [\"bash\", \"-c\", \"ls | head\"]`          | a command can't go through bash. Name the program itself",
            "`\"command\": [\"powershell.exe\", \"ls\"]`               | a command can't go through powershell. Use \"powershell\" instead of \"command\"",
            "`\"command\": [\"ls\", \"{{where}}\"]`                    | {{where}} isn't one of its options or inputs",
            "`\"command\": []`                                         | the command is empty",
            "`\"command\": [\"ls\"], \"inputs\": [{\"id\": \"x\", \"label\": \"L\", \"plain\": \"P\", \"kind\": \"name\"}]` | the command never uses {{x}}",
            "`\"command\": [\"ls\", \"{{x}}\"], \"inputs\": [{\"id\": \"x\", \"label\": \"L\", \"plain\": \"P\", \"kind\": \"name\", \"default\": \"-rf\"}]` | the default for \"x\" isn't allowed: it can't begin with a hyphen.",
            "`\"powershell\": [\"Write-Output '{{x}}'\"], \"inputs\": [{\"id\": \"x\", \"label\": \"L\", \"plain\": \"P\", \"kind\": \"name\"}]` | {{x}} can't be inside quotes: PowerShell gets it quoted already",
            "`\"powershell\": [\"Write-Output \\\"hi\\\"\"]`           | a PowerShell script here can't contain double quotes. Use single ones",
            "`\"powershell\": [\"Start-Process cmd -Verb RunAs\"]`     | OS Commander never asks for administrator rights. Leave out RunAs",
            "`\"command\": [\"ls\"], \"table\": {\"split\": \"words\", \"columns\": [\"A\"], \"sort\": \"-B\"}` | it sorts by \"B\", which isn't a column",
            "`\"command\": [\"ls\"], \"table\": {\"split\": \"pattern\", \"pattern\": \"(a)(b)\", \"columns\": [\"A\"]}` | the pattern has 2 groups for 1 columns",
            "`\"command\": [\"ls\"], \"table\": {\"split\": \"pattern\", \"pattern\": \"(a\", \"columns\": [\"A\"]}` | \"pattern\" isn't a regular expression: Unclosed group",
    })
    void saysWhatIsWrongWithAnOperation(String more, String problem) throws Exception {
        write("mine.json", file(operation("mine.one", more)));
        assertThat(OperationLibrary.load(folder).problems()).containsExactly("mine.json: mine.one: " + problem);
    }

    @Test
    void refusesANewerFormatRatherThanMisreadingIt() throws Exception {
        write("mine.json", file("").replace("\"format\": 1", "\"format\": 2"));
        assertThat(OperationLibrary.load(folder).problems()).containsExactly("mine.json: it needs \"format\": 1 at the top");
    }

    @Test
    void noOperationsAreOfferedOnASystemWeDontKnow() {
        assertThat(bundled().byCategory(new OperatingSystem(Family.OTHER, "FreeBSD", "14", List.of(), "amd64"))).isEmpty();
    }
}
