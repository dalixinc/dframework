package com.dframework.core.exec;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;

class CommandHistoryTest {

    private static AuditLog.Entry entry(String source, String action, Map<String, String> details) {
        return new AuditLog.Entry(Instant.parse("2026-12-07T09:15:30Z"), "user", source, action, details);
    }

    @Test
    void includesOnlyThisToolsCommands() {
        CommandHistory history = new CommandHistory("com.dframework.dig", "run");

        assertThat(history.includes(entry("com.dframework.dig", "run", Map.of()))).isTrue();
        assertThat(history.includes(entry("com.dframework.dig", "explain", Map.of()))).isFalse();
        assertThat(history.includes(entry("com.dframework.git", "run", Map.of()))).isFalse();
    }

    @Test
    void readsExistingCommandsFromTheLogOldestFirst() {
        AuditLog log = AuditLog.inMemory();
        log.record("com.dframework.dig", "run", Map.of("command", "dig a"));
        log.record("com.dframework.dig", "explain", Map.of("command", "dig a"));
        log.record("com.dframework.git", "run", Map.of("command", "git log"));
        log.record("com.dframework.dig", "run", Map.of("command", "dig b"));

        assertThat(new CommandHistory("com.dframework.dig", "run").existing(log))
                .extracting(e -> e.details().get("command"))
                .containsExactly("dig a", "dig b");
    }

    @Test
    void showsAWhatColumnOnlyForSeveralKindsOfCommand() {
        assertThat(new CommandHistory("dig", "run").columns()).containsExactly("Time", "Result", "ms", "Command");
        assertThat(new CommandHistory("git", "log", "show").columns())
                .containsExactly("Time", "What", "Result", "ms", "Command");
    }

    @Test
    void cellsSayWhatRanAndHowItWent() {
        Map<String, String> details = new LinkedHashMap<>();
        details.put("command", "dig gmail.com MX");
        details.put("outcome", "failed");
        details.put("exitCode", "9");
        details.put("durationMs", "5003");
        AuditLog.Entry failed = entry("dig", "run", details);
        AuditLog.Entry ok = entry("dig", "run", Map.of("outcome", "ok", "exitCode", "0"));

        String clock = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault()).format(failed.time());
        assertThat(CommandHistory.cell(failed, "Time")).isEqualTo(clock);
        assertThat(CommandHistory.cell(failed, "What")).isEqualTo("run");
        assertThat(CommandHistory.cell(failed, "Result")).isEqualTo("failed (9)");
        assertThat(CommandHistory.cell(ok, "Result")).isEqualTo("ok");
        assertThat(CommandHistory.cell(failed, "ms")).isEqualTo("5003");
        assertThat(CommandHistory.cell(failed, "Command")).isEqualTo("dig gmail.com MX");
        assertThat(CommandHistory.cell(ok, "Command")).isEmpty();
    }

    @Test
    void saysWhereCommandsAreRecorded() {
        assertThat(CommandHistory.auditNote(AuditLog.inMemory()))
                .isEqualTo("Every command run is recorded in the audit log: memory only, not saved to a file");
    }
}
