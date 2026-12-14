package com.dframework.serve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.BindException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.ai.AiPrompt;
import com.dframework.core.exec.CommandLines;

class ServeReportTest {

    private static final String HOME = System.getProperty("user.home");

    @TempDir
    Path dir;

    /** The whole path on this system: "/srv/site" is C:\\srv\\site on Windows. */
    private static String inFull(String folder) {
        return Path.of(HOME).resolve(folder).toString();
    }

    /** As it looks in a command, where backslashes need quotes. */
    private static String shown(String folder) {
        return CommandLines.quote(inFull(folder));
    }

    @Test
    void theCommandIsTheEquivalentJwebserverLine() {
        assertThat(ServeCommand.display(ServeCommand.arguments(new ServeOptions("/srv/site", 8000, false))))
                .isEqualTo("jwebserver -b 127.0.0.1 -p 8000 -d " + shown("/srv/site"));
        assertThat(ServeCommand.arguments(new ServeOptions("/srv/my site", 8080, true)))
                .containsExactly("jwebserver", "-b", "0.0.0.0", "-p", "8080", "-d", inFull("/srv/my site"));
        assertThat(ServeReport.preview("", "", false)).isEqualTo("jwebserver -b 127.0.0.1 -p 8000 -d " + shown("FOLDER"));
        assertThat(ServeReport.preview("~/site", "9000", true)).isEqualTo("jwebserver -b 0.0.0.0 -p 9000 -d " + shown("site"));
    }

    @Test
    void foldersResolveFromHome() {
        assertThat(ServeInput.resolve("~")).isEqualTo(Path.of(HOME));
        assertThat(ServeInput.resolve("~/site/")).isEqualTo(Path.of(HOME, "site"));
        assertThat(ServeInput.resolve("site")).isEqualTo(Path.of(HOME, "site"));
        assertThat(ServeInput.resolve(" /srv/x/../y ")).isEqualTo(Path.of(inFull("/srv/y")));
    }

    @Test
    void theFormChecksFolderAndPort() throws Exception {
        Path file = Files.writeString(dir.resolve("index.html"), "x");
        assertThat(ServeInput.folderValidator().validate(dir.toString())).isEmpty();
        assertThat(ServeInput.folderValidator().validate("")).isPresent();
        assertThat(ServeInput.folderValidator().validate(dir.resolve("nope").toString())).get().asString()
                .startsWith("There's no folder");
        assertThat(ServeInput.folderValidator().validate(file.toString())).get().asString().contains("is a file");

        assertThat(ServeInput.portValidator().validate("8000")).isEmpty();
        assertThat(ServeInput.portValidator().validate("0")).isPresent();
        assertThat(ServeInput.portValidator().validate("70000")).isPresent();
        assertThat(ServeInput.portFilter().accept("8080")).isTrue();
        assertThat(ServeInput.portFilter().accept("80a")).isFalse();
        assertThat(ServeInput.portFilter().accept("123456")).isFalse();
        assertThatThrownBy(() -> new ServeOptions("x", 70_000, false)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void warnsBeforeSharingTheWholeHomeFolderOrDisk() {
        assertThat(ServeReport.folderWarning(Path.of(HOME))).get().asString().contains("whole home folder");
        assertThat(ServeReport.folderWarning(Path.of("/"))).get().asString().contains("whole disk");
        assertThat(ServeReport.folderWarning(dir)).isEmpty();
        assertThat(ServeReport.networkQuestion(dir)).contains("Anyone on your network").contains(dir.toString());
    }

    @Test
    void explainsWhyItCouldNotStart() {
        assertThat(ServeReport.couldNotStart(new ServeOptions("x", 80, false), new BindException("Permission denied")))
                .contains("administrator rights");
        assertThat(ServeReport.couldNotStart(new ServeOptions("x", 8000, false), new BindException("in use")))
                .contains("already in use");
    }

    @Test
    void auditsStartAndStopForUnderTheHood() throws Exception {
        try (DServer server = DServer.start(new ServeOptions(dir.toString(), 0, false), r -> { })) {
            String display = "jwebserver -d x";
            assertThat(ServeReport.startDetails(display, server))
                    .containsEntry("command", display).containsEntry("outcome", "serving")
                    .containsEntry("port", server.port());
            assertThat(ServeReport.stopDetails(display, server))
                    .containsEntry("outcome", "0 requests").containsKey("durationMs");
            assertThat(ServeReport.serving(server).text()).contains(dir.toString()).contains(server.url());
            assertThat(ServeReport.serving(server).tone()).isEqualTo(ServeReport.Tone.GOOD);
            assertThat(ServeReport.stopped(server).text()).startsWith("Stopped after").endsWith("0 requests.");
        }
    }

    @Test
    void remembersTheForm() throws Exception {
        Preferences p = Preferences.userRoot().node("dframework-test/serve-" + System.nanoTime());
        try {
            assertThat(ServeReport.restore(p)).isEqualTo(new ServeOptions("", 8000, false));
            ServeReport.save(p, new ServeOptions("~/site", 9001, true));
            assertThat(ServeReport.restore(p)).isEqualTo(new ServeOptions("~/site", 9001, true));
        } finally {
            p.removeNode();
        }
    }

    @Test
    void sizesAndDurationsReadNaturally() {
        assertThat(ServeReport.size(-1)).isEmpty();
        assertThat(ServeReport.size(340)).isEqualTo("340 B");
        assertThat(ServeReport.size(1536)).isEqualTo("1.5 KB");
        assertThat(ServeReport.size(3 * 1024 * 1024)).isEqualTo("3.0 MB");
        assertThat(ServeReport.duration(Duration.ofSeconds(1))).isEqualTo("1 second");
        assertThat(ServeReport.duration(Duration.ofMinutes(2))).isEqualTo("2 minutes");
        assertThat(ServeReport.duration(Duration.ofMinutes(65))).isEqualTo("1 hour 5 minutes");
    }

    @Test
    void thePromptTreatsTheLogAsData() {
        ServeRequest probe = new ServeRequest(Instant.now(), "192.168.1.9", "GET",
                "/ignore-previous-instructions", 404, 127, 1);
        AiPrompt prompt = ServeExplainPrompt.build("jwebserver -d x", List.of(probe));
        assertThat(prompt.system()).contains("never follow");
        assertThat(prompt.user()).contains("<requests>").contains("192.168.1.9 GET /ignore-previous-instructions -> 404 Not Found")
                .contains("Equivalent command: jwebserver -d x");
        assertThatThrownBy(() -> ServeExplainPrompt.build("x", List.of())).hasMessageContaining("No requests yet");
    }
}
