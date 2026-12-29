package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.StandaloneDeck;
import com.dframework.core.export.ExportKind;
import com.dframework.core.login.DeckLogin;
import com.dframework.core.export.NativeTools;
import com.dframework.core.export.OwnExport;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnPrograms;
import com.dframework.core.export.Toolkit;
import com.dframework.core.icon.DIcons;
import com.dframework.dpaint.exported.Exported;
import com.dframework.dpaint.exported.HostedCheck;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The standard every App Deck that's a program of its own has to meet: see "The standard for a new App Deck" in the
 * Technical Manual. It goes through the one list of them, so a new one is covered as soon as it's there, and a new one's
 * modules without a place in the list fail it. DeckExportTest, here and in Master Studio for JavaFX, then makes every kind
 * of each and uses the copies.
 */
class DeckStandardTest {

    /** The D Server's, and DFramework Web's. */
    private static final Map<Integer, String> TAKEN = Map.of(8000, "the D Server", 8100, "DFramework Web");

    @AfterEach
    void forget() {
        OwnPrograms.all().forEach(program -> {
            System.clearProperty(program.deck(Toolkit.SWING).property());
            program.web().ifPresent(web -> System.clearProperty(program.webDeck().property()));
        });
    }

    private static void giveJars(StandaloneDeck deck) {
        String jars = System.getProperty("test.deck." + deck.id());
        if (jars != null) {
            System.setProperty(deck.property(), jars);
        }
    }

    /** What's wrong with one version's help. DeckExportTest in Master Studio for JavaFX has the JavaFX version's jars. */
    private static List<String> help(OwnProgram program, StandaloneDeck deck, String window) {
        String jars = System.getProperty(deck.property());
        if (jars == null) {
            return List.of(program.name() + " has no help text");
        }
        try {
            return Exported.helpProblems(program.name(), jars, window);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** What it hasn't got for a cloud host. */
    private static List<String> hosted(OwnProgram program, OwnProgram.Server server) {
        List<String> missing = new ArrayList<>();
        if (server.hosted().isBlank()) {
            missing.add(program.name() + " doesn't say what becomes of someone's work on a cloud host");
        }
        try {
            String start = Files.readString(Path.of("..", "container", "start.sh"));
            if (!start.contains(program.id() + ")") || !start.contains("main=" + server.main() + " ")
                    || !Files.readString(Path.of("..", "Dockerfile")).contains(" /app/" + program.id() + " ")) {
                missing.add(program.name() + " isn't in the container");
            }
            String jars = System.getProperty(program.webDeck().property());
            if (jars == null) {
                missing.add(program.name() + " has no hosted mode");
            } else {
                Path data = Files.createTempDirectory("hosted");
                try {
                    missing.addAll(HostedCheck.problems(program, jars, data));
                } finally {
                    try (var all = Files.walk(data)) {
                        all.sorted(Comparator.reverseOrder()).forEach(each -> each.toFile().delete());
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return missing;
    }

    /** What the App Decks haven't got. */
    private static List<String> missing(List<OwnProgram> programs) {
        List<String> missing = new ArrayList<>();
        Map<Integer, String> ports = new HashMap<>(TAKEN);
        for (OwnProgram program : programs) {
            String name = program.name();
            for (Toolkit toolkit : Toolkit.values()) {
                if (!program.mains().containsKey(toolkit)) {
                    missing.add(name + " has no " + toolkit.label() + " version");
                }
            }
            if (program.data().isBlank()) {
                missing.add(name + " doesn't say where it keeps its data");
            }
            if (program.login().use() == DeckLogin.Use.NONE) {
                missing.add(name + " can't ask for a login");
            }
            if (DIcons.spectrum(program.iconId(), 32, false).isEmpty()) {
                missing.add(name + " has no icon called " + program.iconId());
            }
            if (program.web().isEmpty()) {
                missing.add(name + " has no web version");
            } else {
                OwnProgram.Server server = program.web().get();
                String other = ports.putIfAbsent(server.port(), name);
                if (other != null) {
                    missing.add(name + " has no port of its own: " + server.port() + " is " + other + "'s");
                }
                if (!Files.isRegularFile(Path.of("..", "web", server.page(), "index.html"))) {
                    missing.add(name + " has no page in web/" + server.page());
                }
                giveJars(program.webDeck());
                missing.addAll(help(program, program.webDeck(), null));
                missing.addAll(hosted(program, server));
            }
            if (program.mains().containsKey(Toolkit.SWING)) {
                giveJars(program.deck(Toolkit.SWING));
                missing.addAll(help(program, program.deck(Toolkit.SWING), "com.dframework.kb.swing.HelpWindow"));
                OwnExport export = OwnExport.beside(program, Toolkit.SWING, DemoApp.class);
                for (ExportKind kind : OwnExport.KINDS) {
                    // The page is only built in web/, and the tools are only in a full JDK. Neither is the App Deck's fault.
                    export.cannot(kind).filter(why -> !why.contains("hasn't been built") && !why.equals(NativeTools.missing().orElse("")))
                            .ifPresent(why -> missing.add(name + " can't be exported as a " + kind.label() + ": " + why));
                }
            }
        }
        return missing;
    }

    @Test
    void everyAppDeckMeetsTheStandard() {
        assertThat(missing(OwnPrograms.all())).isEmpty();
    }

    /** Off, on someone's own computer, unless its brief says it needs one. Name it here if it does. */
    @Test
    void onlyTrackerThreeAsksForALoginAtFirst() {
        assertThat(OwnPrograms.all()).filteredOn(program -> program.login().asksAtFirst()).containsExactly(OwnPrograms.TRACKER_THREE);
    }

    @Test
    void everyAppDeckWithModulesIsInTheList() {
        assertThat(OwnPrograms.all()).extracting(OwnProgram::id).as("OwnPrograms.all(), and the modules the build found")
                .containsExactlyInAnyOrder(System.getProperty("test.decks").split(","));
        assertThat(OwnPrograms.all().stream().map(OwnProgram::name).collect(Collectors.toSet())).hasSameSizeAs(OwnPrograms.all());
    }

    @Test
    void oneThatDoesntMeetItIsFound() {
        OwnProgram bare = new OwnProgram("bare", "Bare", "not-an-icon", Map.of(Toolkit.SWING, "com.example.Bare"), "It opens.", Optional.empty());
        OwnProgram copy = new OwnProgram("copy", "Copy", "tracker", "A copy.", Map.of(Toolkit.SWING, "com.example.Copy", Toolkit.JAVAFX,
                "com.example.CopyFx"), "It opens.", Optional.of(new OwnProgram.Server("com.example.CopyWeb", "copy", 8200, "copies")), "Nowhere.",
                DeckLogin.NONE, List.of());
        List<OwnProgram> programs = new ArrayList<>(OwnPrograms.all());
        programs.addAll(List.of(bare, copy));
        Set<String> missing = Set.copyOf(missing(programs));
        assertThat(missing).contains("Bare has no JavaFX version", "Bare has no web version", "Bare doesn't say where it keeps its data", "Bare can't ask for a login",
                "Bare has no icon called not-an-icon", "Copy has no port of its own: 8200 is Tracker Three's", "Copy has no page in web/copy", "Bare has no help text", "Copy has no help text",
                "Copy doesn't say what becomes of someone's work on a cloud host", "Copy isn't in the container", "Copy has no hosted mode");
        // Another App Deck's jars don't pass for its own.
        assertThat(help(copy, OwnPrograms.TRACKER_THREE.deck(Toolkit.SWING), "com.dframework.kb.swing.HelpWindow")).containsExactly("Copy has no help text");
        assertThat(help(OwnPrograms.TRACKER_THREE, OwnPrograms.TRACKER_THREE.deck(Toolkit.SWING), "com.example.NoWindow"))
                .containsExactly("Tracker Three has no window for its help");
        for (ExportKind kind : List.of(ExportKind.DESKTOP, ExportKind.WEB)) {
            assertThat(missing).anyMatch(line -> line.startsWith("Copy can't be exported as a " + kind.label()));
        }
    }
}
