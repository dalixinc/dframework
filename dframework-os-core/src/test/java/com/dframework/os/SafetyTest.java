package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.os.Commander.Confirmation;
import com.dframework.os.Probe.Limits;
import com.dframework.os.Safety.Level;

/** What has to be allowed, and confirmed, before anything runs. */
class SafetyTest {

    private final Preferences node = Preferences.userRoot().node("com/dframework/test/os-safety-" + UUID.randomUUID());
    private final OsSettings settings = new OsSettings(node);
    private final FakeComputer zorin = TestSystems.zorinComputer();
    private final Commander commander = new Commander(zorin, settings);

    @TempDir
    Path folder;

    @BeforeEach
    void programs() {
        zorin.programs.put("rm", List.of());
        zorin.programs.put("cat", List.of("x"));
    }

    @AfterEach
    void cleanUp() throws Exception {
        node.removeNode();
    }

    private OperationLibrary library(String command) throws Exception {
        Files.writeString(folder.resolve("mine.json"), """
                {"format": 1, "category": "Mine", "os": ["linux"], "operations": [
                  {"id": "mine.remove", "title": "Tidy", "plain": "P", "risk": "changes-system", "command": ["rm", "{{file}}"],
                   "inputs": [{"id": "file", "label": "File", "plain": "P", "kind": "folder", "default": "/x"}]},
                  {"id": "mine.look", "title": "Look", "plain": "P", "risk": "read-only", "command": %s}]}""".formatted(command));
        OperationLibrary library = OperationLibrary.load(folder);
        assertThat(library.problems()).isEmpty();
        return library;
    }

    private Operation remove() throws Exception {
        return library("[\"cat\", \"/x\"]").find("mine.remove").orElseThrow();
    }

    private Operation look(String command) throws Exception {
        return library(command).find("mine.look").orElseThrow();
    }

    private static Choices file(String path) {
        return new Choices(Map.of(), Map.of("file", path));
    }

    private void refuses(Operation operation, Choices choices, Confirmation confirmed) {
        int before = zorin.ran.size();
        assertThatThrownBy(() -> commander.run(operation, choices, confirmed, Limits.USUAL)).isInstanceOf(IllegalStateException.class);
        assertThat(zorin.ran).as("not even started").hasSize(before);
    }

    @Test
    void onlyLooksUnlessToldOtherwise() throws Exception {
        assertThat(settings.level()).isEqualTo(Level.LOOK);
        assertThat(commander.allows(remove())).isFalse();
        assertThat(commander.readiness(remove()).reason()).contains("set to only look");
        refuses(remove(), Choices.DEFAULTS, commander.confirmation(remove(), Choices.DEFAULTS).orElseThrow());
        node.put("safety.level", "everything");
        assertThat(settings.level()).as("a level nobody has heard of").isEqualTo(Level.LOOK);
    }

    @Test
    void neverChangesTheSystemWithoutAConfirmation() throws Exception {
        settings.setLevel(Level.ASK);
        Operation remove = remove();
        assertThat(commander.readiness(remove).ready()).isTrue();
        assertThatThrownBy(() -> commander.run(remove, Choices.DEFAULTS, Limits.USUAL)).hasMessageContaining("has to be confirmed");
        refuses(remove, Choices.DEFAULTS, null);

        commander.run(remove, file("/a"), commander.confirmation(remove, file("/a")).orElseThrow(), Limits.USUAL);
        assertThat(zorin.ran).containsExactly(List.of("rm", "/a"));
    }

    @Test
    void aConfirmationIsForOneRunOfThatExactCommand() throws Exception {
        settings.setLevel(Level.ASK);
        Operation remove = remove();
        Confirmation yes = commander.confirmation(remove, file("/a")).orElseThrow();
        refuses(remove, file("/b"), yes);
        commander.run(remove, file("/a"), yes, Limits.USUAL);
        refuses(remove, file("/a"), yes);
        assertThat(commander.confirmation(remove, file("/a"))).as("asks again").isPresent();
    }

    @Test
    void repeatingOneFromTheHistoryAsksAgain() throws Exception {
        settings.setLevel(Level.ASK);
        Operation remove = remove();
        Commander.Result result = commander.run(remove, file("/a"), commander.confirmation(remove, file("/a")).orElseThrow(), Limits.USUAL);
        RunHistory history = new RunHistory(folder.resolve("history.jsonl"));
        history.add(PastRun.of(Instant.now(), commander.os(), file("/a"), result), 10);

        PastRun past = history.runs().get(0);
        OperationMenu menu = OperationMenu.of(OperationLibrary.load(folder), commander);
        Operation again = menu.find(past.operation()).orElseThrow().operation();
        assertThat(past.whyNot(menu, commander.os())).isEmpty();
        refuses(again, past.choices(), null);
        assertThat(commander.confirmation(again, past.choices())).get()
                .satisfies(asked -> assertThat(OperationsReport.confirmCommand(asked)).isEqualTo("rm /a"));

        settings.setLevel(Level.LOOK);
        assertThat(past.whyNot(OperationMenu.of(OperationLibrary.load(folder), commander), commander.os())).contains("only look");
    }

    @Test
    void turningTheLevelDownCountsEvenAfterAYes() throws Exception {
        settings.setLevel(Level.ASK);
        Confirmation yes = commander.confirmation(remove(), Choices.DEFAULTS).orElseThrow();
        settings.setLevel(Level.LOOK);
        refuses(yes.operation(), Choices.DEFAULTS, yes);
    }

    @Test
    void asksOnceAboutEachHomeMadeOperationAndAgainWhenItChanges() throws Exception {
        Operation look = look("[\"cat\", \"/x\"]");
        refuses(look, Choices.DEFAULTS, null);
        commander.run(look, Choices.DEFAULTS, commander.confirmation(look, Choices.DEFAULTS).orElseThrow(), Limits.USUAL);
        assertThat(commander.confirmation(look("[\"cat\", \"/x\"]"), Choices.DEFAULTS)).as("the same, read again").isEmpty();
        commander.run(look, Choices.DEFAULTS, Limits.USUAL);

        assertThat(commander.confirmation(look("[\"cat\", \"/y\"]"), Choices.DEFAULTS)).as("another file").isPresent();
        assertThat(look("[\"cat\", \"a\", \"b\"]").fingerprint()).isNotEqualTo(look("[\"cat\", \"a, b\"]").fingerprint());
        settings.reset();
        assertThat(commander.confirmation(look, Choices.DEFAULTS)).as("after going back to the defaults").isPresent();
    }

    @Test
    void sayingYesIsNotRememberedIfItNeverRan() throws Exception {
        Operation look = look("[\"cat\", \"/x\"]");
        assertThat(commander.confirmation(look, Choices.DEFAULTS)).isPresent();
        assertThat(commander.confirmation(look, Choices.DEFAULTS)).isPresent();
    }

    @Test
    void bundledOperationsThatLookNeverAsk() {
        for (Operation operation : OperationLibrary.load(folder.resolve("none")).operations()) {
            if (operation.risk() == Operation.Risk.READ_ONLY && operation.inputs().isEmpty()) {
                assertThat(commander.confirmation(operation, Choices.DEFAULTS)).as(operation.id()).isEmpty();
            }
        }
    }

    @Test
    void neverMeansNeverAtEitherLevel() throws Exception {
        Operation look = look("[\"cat\", \"/x\"]");
        Operation memory = OperationLibrary.load(folder).find("linux.processes.memory").orElseThrow();
        for (Level level : Level.values()) {
            settings.setLevel(level);
            settings.setNever(" mine.look ,, PROCESSES");
            for (Operation operation : List.of(look, memory)) {
                assertThat(commander.readiness(operation).reason()).contains("Never run");
                refuses(operation, Choices.DEFAULTS, commander.confirmation(operation, Choices.DEFAULTS).orElse(null));
            }
            settings.reset();
            assertThat(commander.allows(look)).as("the defaults don't allow more than before").isFalse();
            settings.setNever("");
            assertThat(commander.allows(look)).isTrue();
        }
    }

    @Test
    void saysWhenANameOnTheNeverListIsMisspelt() {
        OperationMenu menu = OperationMenu.of(OperationLibrary.load(folder), commander);
        assertThat(OsSettings.unknown("Processes, linux.processes.memory", menu)).isEmpty();
        assertThat(OsSettings.unknown("Proceses", menu)).get().asString().contains("called proceses on this computer");
        assertThat(OsSettings.unknown("Proceses", OperationMenu.NONE)).as("nothing read yet").isEmpty();
        assertThat(settings.setNever("x".repeat(9000))).isFalse();
    }

    @Test
    void theQuestionSaysWhatWouldRunAndWhoseItIs() throws Exception {
        settings.setLevel(Level.ASK);
        Confirmation asked = commander.confirmation(remove(), file("/a b")).orElseThrow();
        assertThat(OperationsReport.confirmTitle(asked)).isEqualTo("Run “Tidy”?");
        assertThat(OperationsReport.confirmText(asked)).contains("changes the system", "mine.json", "every time");
        assertThat(OperationsReport.confirmCommand(asked)).isEqualTo("rm '/a b'");
        assertThat(OperationsReport.visible("a‮b\nc")).as("nothing hidden").isEqualTo("a\\u{202e}b\\u{a}c");
    }
}
