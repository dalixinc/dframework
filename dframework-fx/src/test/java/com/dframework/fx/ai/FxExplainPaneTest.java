package com.dframework.fx.ai;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiPrompt;
import com.dframework.core.audit.AuditLog;
import com.dframework.fx.FxToolkit;

class FxExplainPaneTest {

    private static final AiPrompt PROMPT = new AiPrompt("Explain DNS.", "dig example.com A");

    private final AuditLog audit = AuditLog.inMemory();

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    /** An assistant that streams two pieces, or blocks until interrupted when {@code hang} is set. */
    private static AiAssistant assistant(boolean hang, Optional<String> setupHint) {
        return new AiAssistant() {
            @Override
            public String name() {
                return "Fake";
            }

            @Override
            public String model() {
                return "fake-1";
            }

            @Override
            public String provider() {
                return "Nobody";
            }

            @Override
            public Optional<String> setupHint() {
                return setupHint;
            }

            @Override
            public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) throws AiException {
                if (hang) {
                    try {
                        Thread.sleep(30_000);
                    } catch (InterruptedException e) {
                        throw new AiException(AiException.Kind.CANCELLED, "Cancelled.", e);
                    }
                }
                onText.accept("The name ");
                onText.accept("resolves.");
                return new AiAnswer("The name resolves.", "fake-1", 100, 20, "end_turn", 1500);
            }
        };
    }

    private void awaitAuditEntry() throws InterruptedException {
        CountDownLatch recorded = new CountDownLatch(1);
        audit.addListener(e -> recorded.countDown());
        if (audit.recent().isEmpty()) {
            assertThat(recorded.await(10, TimeUnit.SECONDS)).as("explanation recorded").isTrue();
        }
    }

    @Test
    void streamsTheAnswerAndAuditsIt() throws Exception {
        FxExplainPane pane = onFx(() -> {
            FxExplainPane p = new FxExplainPane(assistant(false, Optional.empty()), audit, "test", null);
            p.explain("dig example.com A", PROMPT);
            assertThat(p.isRunning()).isTrue();
            return p;
        });

        awaitAuditEntry();
        onFx(() -> {
            assertThat(pane.isRunning()).isFalse();
            assertThat(pane.getAnswerText()).isEqualTo("The name resolves.");
            assertThat(pane.getFooterText()).startsWith("Answered by fake-1");
        });
        AuditLog.Entry entry = audit.recent().get(0);
        assertThat(entry.source()).isEqualTo("test");
        assertThat(entry.action()).isEqualTo("explain");
        assertThat(entry.details()).containsEntry("command", "dig example.com A").containsEntry("outcome", "ok")
                .containsEntry("assistant", "Fake");
    }

    @Test
    void stoppingIsRecordedAsCancelled() throws Exception {
        FxExplainPane pane = onFx(() -> {
            FxExplainPane p = new FxExplainPane(assistant(true, Optional.empty()), audit, "test", null);
            p.explain("dig example.com A", PROMPT);
            p.cancel();
            return p;
        });

        awaitAuditEntry();
        onFx(() -> {
            assertThat(pane.isRunning()).isFalse();
            assertThat(pane.getFooterText()).isEqualTo("Stopped.");
        });
        assertThat(audit.recent().get(0).details()).containsEntry("outcome", "cancelled");
    }

    @Test
    void anAssistantThatNeedsSetupSendsNothing() throws Exception {
        onFx(() -> {
            FxExplainPane p = new FxExplainPane(assistant(false, Optional.of("Set an API key first.")), audit, "test", null);
            assertThat(p.getAnswerText()).isEqualTo("Set an API key first.");

            p.explain("dig example.com A", PROMPT);

            assertThat(p.isRunning()).isFalse();
            assertThat(p.getAnswerText()).isEqualTo("Set an API key first.");
        });
        assertThat(audit.recent()).isEmpty();
    }
}
