package com.dframework.fx.exec;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.fx.FxToolkit;

import javafx.scene.Scene;
import javafx.scene.layout.StackPane;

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

    @Test
    void itsMinimumHeightStaysPutAsCommandsArrive() throws Exception {
        AuditLog log = AuditLog.inMemory();
        FxCommandPane pane = new FxCommandPane(log, "serve", "serve");
        double[] before = new double[1];
        onFx(() -> {
            new Scene(new StackPane(pane), 600, 400);
            pane.applyCss();
            pane.layout();
            before[0] = pane.minHeight(600);
        });
        log.record("serve", "serve", Map.of("command", "jwebserver -d x", "outcome", "serving"));
        onFx(() -> { });   // let the listener's runLater land
        onFx(() -> {
            pane.applyCss();
            pane.layout();
            assertThat(pane.getHistoryTable().getItems()).hasSize(1);
            // A split sized the pane from its minimum; if that grew, the audit note would cover the rows.
            assertThat(pane.minHeight(600)).isEqualTo(before[0]);
            assertThat(pane.getHistoryTable().minHeight(600)).isEqualTo(FxCommandPane.HISTORY_MIN_HEIGHT);
        });
    }

    @Test
    void leavesTheHistoryOutWhenShortOfHeight() throws Exception {
        FxCommandPane pane = new FxCommandPane(AuditLog.inMemory(), "serve", "serve");
        pane.setCommand("jwebserver -d x");
        StackPane root = new StackPane(pane);
        onFx(() -> {
            new Scene(root, 600, 400);
            root.applyCss();
            root.layout();
            double least = pane.minHeight(600);
            double full = pane.prefHeight(600);
            assertThat(pane.isHistoryShown()).as("room for it at 400").isTrue();

            // As short as it may go: the command and the audit note, and no history.
            pane.resize(600, least);
            pane.layout();
            assertThat(pane.isHistoryShown()).isFalse();
            assertThat(pane.getHistoryTable().isVisible()).isFalse();
            assertThat(pane.minHeight(600)).as("the minimum doesn't change with it").isEqualTo(least);
            assertThat(least).as("less than with a history").isLessThan(full - FxCommandPane.HISTORY_MIN_HEIGHT);
            assertThat(pane.prefHeight(600)).as("still asks for room for the history").isEqualTo(full);

            pane.resize(600, 400);
            pane.layout();
            assertThat(pane.isHistoryShown()).as("back once there's room").isTrue();
        });
    }
}
