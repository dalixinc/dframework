package com.dframework.core.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;

class ExplainReportTest {

    private static final AiPrompt PROMPT = new AiPrompt("system", "user text");

    private static AiAssistant assistant(Optional<String> setupHint) {
        return new AiAssistant() {
            @Override
            public String name() {
                return "Claude";
            }

            @Override
            public String model() {
                return "claude-opus-5-5";
            }

            @Override
            public String provider() {
                return "Anthropic";
            }

            @Override
            public Optional<String> setupHint() {
                return setupHint;
            }

            @Override
            public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static final AiAssistant AI = assistant(Optional.empty());

    @Test
    void tellsTheUserWhereTheirDataGoes() {
        assertThat(ExplainReport.disclosure(AI))
                .isEqualTo("Claude (claude-opus-5-5). Explaining sends the command and its output to Anthropic.");
        assertThat(ExplainReport.sentTitle(AI)).isEqualTo("What was sent to Claude");
        assertThat(ExplainReport.asking(AI)).isEqualTo("Asking Claude…");
    }

    @Test
    void idleTextIsTheSetupHintWhenThereIsOne() {
        assertThat(ExplainReport.idle(AI)).startsWith("Run a command, then press \"Explain with AI\"");
        assertThat(ExplainReport.idle(assistant(Optional.of("Set ANTHROPIC_API_KEY first."))))
                .isEqualTo("Set ANTHROPIC_API_KEY first.");
    }

    @Test
    void anAnswerIsRecordedWithItsCost() {
        ExplainReport report = new ExplainReport("dig gmail.com MX", AI, PROMPT);

        String footer = report.answered(new AiAnswer("text", "claude-opus-5-5", 1200, 340, "end_turn", 2500));

        assertThat(footer).startsWith("Answered by claude-opus-5-5  ·  ").contains(" tokens in, ").endsWith(" out  ·  "
                + String.format("%.1f s", 2.5));
        assertThat(report.details())
                .containsEntry("command", "dig gmail.com MX")
                .containsEntry("assistant", "Claude")
                .containsEntry("model", "claude-opus-5-5")
                .containsEntry("promptChars", "system".length() + "user text".length())
                .containsEntry("outcome", "ok")
                .containsEntry("inputTokens", 1200L)
                .containsEntry("outputTokens", 340L)
                .containsEntry("durationMs", 2500L);
    }

    @Test
    void cancellingIsRecorded() {
        ExplainReport report = new ExplainReport("dig", AI, PROMPT);

        assertThat(report.cancelled()).isEqualTo("Stopped.");
        assertThat(report.details()).containsEntry("outcome", "cancelled");
    }

    @Test
    void aFailureSaysWhyAndRecordsItsKind() {
        ExplainReport report = new ExplainReport("dig", AI, PROMPT);

        ExplainReport.Failure failure = report.failed(
                new AiException(AiException.Kind.RATE_LIMITED, "Too many requests.", null));

        assertThat(failure).isEqualTo(new ExplainReport.Failure("Too many requests.", "No explanation: Too many requests."));
        assertThat(report.details()).containsEntry("outcome", "rate_limited").containsEntry("error", "Too many requests.");
    }

    @Test
    void aCancelledRequestFailureReadsAsStopped() {
        ExplainReport report = new ExplainReport("dig", AI, PROMPT);

        assertThat(report.failed(new AiException(AiException.Kind.CANCELLED, "Cancelled.", null)).footer())
                .isEqualTo("Stopped.");
        assertThat(report.details()).containsEntry("outcome", "cancelled");
    }

    @Test
    void anUnexpectedExceptionIsShownWhole() {
        ExplainReport report = new ExplainReport("dig", AI, PROMPT);

        ExplainReport.Failure failure = report.failed(new IllegalStateException("boom"));

        assertThat(failure.message()).isEqualTo("java.lang.IllegalStateException: boom");
        assertThat(report.details()).containsEntry("outcome", "other");
    }

    private static final AiAssistant OPENROUTER = new AiAssistant() {
        @Override
        public String name() {
            return "OpenRouter";
        }

        @Override
        public String model() {
            return "anthropic/claude-opus-5.5";
        }

        @Override
        public String provider() {
            return "OpenRouter";
        }

        @Override
        public Optional<String> gateway() {
            return Optional.of("OpenRouter");
        }

        @Override
        public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) {
            throw new UnsupportedOperationException();
        }
    };

    @Test
    void throughAGatewayTheDisclosureFooterAndAuditSaySo() {
        assertThat(ExplainReport.disclosure(OPENROUTER)).isEqualTo(
                "Explaining sends the command and its output to OpenRouter, for anthropic/claude-opus-5.5.");
        assertThat(ExplainReport.idle(OPENROUTER)).endsWith(
                "The command and its output go to OpenRouter, which passes them to the company that makes the model.");
        ExplainReport report = new ExplainReport("dig", OPENROUTER, PROMPT);

        String footer = report.answered(new AiAnswer("ok", "anthropic/claude-opus-5.5", 10, 5, "end_turn", 1200));

        assertThat(footer).startsWith("Answered by anthropic/claude-opus-5.5 through OpenRouter  ·  ");
        assertThat(report.details()).containsEntry("gateway", "OpenRouter")
                .containsEntry("model", "anthropic/claude-opus-5.5")
                .containsEntry("answeredBy", "anthropic/claude-opus-5.5");
    }

    @Test
    void withoutAGatewayNothingChanges() {
        ExplainReport report = new ExplainReport("dig", AI, PROMPT);

        assertThat(report.answered(new AiAnswer("ok", "claude-opus-5-5", 10, 5, "end_turn", 1200)))
                .startsWith("Answered by claude-opus-5-5  ·  ");
        assertThat(report.details()).doesNotContainKey("gateway");
    }
}
