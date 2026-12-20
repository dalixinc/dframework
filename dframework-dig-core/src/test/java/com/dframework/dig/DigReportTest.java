package com.dframework.dig;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;

import com.dframework.core.exec.CommandRunner;
import com.dframework.dig.DigOptions.Flag;
import com.dframework.dig.DigReport.Tone;

class DigReportTest {

    private static final DigOptions MX = new DigOptions("gmail.com", "MX", "1.1.1.1", EnumSet.noneOf(Flag.class), 5);

    private static DigOutput.Summary summary(String status, List<String> problems) {
        return new DigOutput.Summary(status, 14, "1.1.1.1", "UDP", 87, 2, 0, problems);
    }

    @Test
    void previewStandsInForAMissingName() {
        assertThat(DigReport.preview(new DigOptions("", "A", "", EnumSet.noneOf(Flag.class), 5))).isEqualTo("dig NAME A");
        assertThat(DigReport.preview(MX)).isEqualTo("dig @1.1.1.1 gmail.com MX");
    }

    @Test
    void statusLineSaysWhatHappenedInTheRightTone() {
        CommandRunner.Outcome ok = new CommandRunner.Outcome(0, 30, false, false, List.of());
        CommandRunner.Outcome failed = new CommandRunner.Outcome(9, 5000, false, false, List.of());
        CommandRunner.Outcome cancelled = new CommandRunner.Outcome(-1, 120, true, false, List.of());

        assertThat(DigReport.finished(ok, summary("NOERROR", List.of()))).isEqualTo(new DigReport.Status(Tone.GOOD,
                "NOERROR  ·  2 answers  ·  14 ms  ·  asked 1.1.1.1 over UDP  ·  87 bytes"));
        assertThat(DigReport.finished(ok, summary("NXDOMAIN", List.of())).tone()).isEqualTo(Tone.WARNING);
        assertThat(DigReport.finished(ok, summary("SERVFAIL", List.of())).tone()).isEqualTo(Tone.BAD);
        assertThat(DigReport.finished(failed, summary(null, List.of("connection timed out; no servers could be reached"))))
                .isEqualTo(new DigReport.Status(Tone.BAD,
                        "dig failed (exit code 9): connection timed out; no servers could be reached"));
        assertThat(DigReport.finished(cancelled, summary(null, List.of())))
                .isEqualTo(new DigReport.Status(Tone.WARNING, "Cancelled after 120 ms."));
    }

    @Test
    void auditRecordsTheCommandAndHowItWent() {
        CommandRunner.Outcome ok = new CommandRunner.Outcome(0, 30, false, false, List.of("a", "b"));
        DigOutput.Result result = new DigOutput.Result(List.of(), summary("NOERROR", List.of()));

        assertThat(DigReport.auditDetails(MX, "dig @1.1.1.1 gmail.com MX", ok, result))
                .containsEntry("command", "dig @1.1.1.1 gmail.com MX")
                .containsEntry("outcome", "ok")
                .containsEntry("type", "MX")
                .containsEntry("server", "1.1.1.1")
                .containsEntry("outputLines", 2);
        assertThat(DigReport.auditDetails(MX, "dig", new IOException("Cannot run program \"dig\"")))
                .containsEntry("outcome", "error")
                .containsEntry("error", "Cannot run program \"dig\"");
    }

    @Test
    void settingsRoundTrip() throws Exception {
        Preferences p = Preferences.userRoot().node("com/dframework/test/dig-" + UUID.randomUUID());
        try {
            assertThat(DigReport.restore(p)).isEqualTo(new DigOptions("", "A", "", EnumSet.noneOf(Flag.class), 5));
            DigOptions saved = new DigOptions("8.8.8.8", "A", "9.9.9.9", EnumSet.of(Flag.REVERSE, Flag.TCP), 9);

            DigReport.save(p, saved);

            assertThat(DigReport.restore(p)).isEqualTo(saved);
        } finally {
            p.removeNode();
        }
    }

    @Test
    void missingDigBannerLetsEachToolkitStyleItsParts() {
        assertThat(DigReport.MISSING_DIG).startsWith("dig was not found on this computer's PATH. Install it")
                .contains("sudo apt install bind9-dnsutils (Debian, Ubuntu)").doesNotContain("<");
        assertThat(DigReport.missingDig(s -> "<b>" + s + "</b>", s -> "<code>" + s + "</code>"))
                .startsWith("<b>dig was not found on this computer's PATH.</b> Install it")
                .contains("<code>sudo dnf install bind-utils</code> (Fedora)", "<code>brew install bind</code> (macOS)",
                        "<code>winget install ISC.Bind</code> (Windows)");
    }

    @Test
    void theIconIsThere() {
        assertThat(DigInfo.iconUrl()).isNotNull();
    }
}
