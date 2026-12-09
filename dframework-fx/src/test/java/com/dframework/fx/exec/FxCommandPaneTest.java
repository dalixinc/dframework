package com.dframework.fx.exec;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.fx.FxToolkit;

class FxCommandPaneTest {

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @Test
    void listsThisToolsCommandsNewestFirstAndFollowsTheLog() throws Exception {
        AuditLog log = AuditLog.inMemory();
        log.record("dig", "run", Map.of("command", "dig a", "outcome", "ok"));
        log.record("git", "run", Map.of("command", "git log"));
        log.record("dig", "explain", Map.of("command", "dig a"));

        FxCommandPane pane = onFx(() -> new FxCommandPane(log, "dig", "run"));
        log.record("dig", "run", Map.of("command", "dig b", "outcome", "failed", "exitCode", "9"));
        onFx(() -> { });   // let the listener's runLater land

        onFx(() -> {
            assertThat(pane.getHistoryTable().getColumns()).extracting(c -> c.getText())
                    .containsExactly("Time", "Result", "ms", "Command");
            assertThat(pane.getHistoryTable().getItems()).extracting(e -> e.details().get("command"))
                    .containsExactly("dig b", "dig a");
            pane.dispose();
        });

        log.record("dig", "run", Map.of("command", "dig c"));
        onFx(() -> assertThat(pane.getHistoryTable().getItems()).as("stops following once disposed").hasSize(2));
    }

    @Test
    void showsTheCommandToRun() throws Exception {
        onFx(() -> {
            FxCommandPane pane = new FxCommandPane(AuditLog.inMemory(), "dig", "run");
            pane.setCommand("dig example.com A");
            assertThat(pane.getCommand()).isEqualTo("dig example.com A");
        });
    }
}
