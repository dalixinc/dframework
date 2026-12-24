package com.dframework.fx.ai;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelChoice;
import com.dframework.core.ai.AiModelList;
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
            assertThat(recorded.await(60, TimeUnit.SECONDS)).as("explanation recorded").isTrue();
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

    /** A stand-in for an assistant that offers many models, as OpenRouter does. */
    private static final class ChoosingAi implements AiAssistant, AiModelChoice {
        private final AiModelList list;
        private volatile String chosen = "anthropic/claude-opus-5.5";
        private final List<String> askedWith = new java.util.concurrent.CopyOnWriteArrayList<>();

        ChoosingAi(AiModelList list) {
            this.list = list;
        }

        public String name() { return "OpenRouter"; }
        public String model() { return chosen; }
        public String provider() { return "OpenRouter"; }
        public Optional<String> gateway() { return Optional.of("OpenRouter"); }
        public Optional<AiModelChoice> modelChoice() { return Optional.of(this); }
        public AiModelList load() { return list; }
        public String chosen() { return chosen; }
        public void choose(String id) { chosen = id; }

        public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) {
            askedWith.add(chosen);
            return new AiAnswer("ok", chosen, 10, 2, "end_turn", 5);
        }
    }

    private static final List<AiModel> MODELS = List.of(
            new AiModel("anthropic/claude-opus-5.5", "Anthropic: Claude Opus 5.5"),
            new AiModel("anthropic/claude-sonnet-5.6", "Anthropic: Claude Sonnet 5.6"),
            new AiModel("google/gemini-4-neon", "Google: Gemini 4 Neon"),
            new AiModel("openai/gpt-6.2-astra", "OpenAI: GPT-6.2 Astra"));

    private static List<String> shownIds(ModelPicker picker) throws Exception {
        return onFx(() -> picker.box().getItems().stream().map(AiModel::id).toList());
    }

    private static void waitForList(ModelPicker picker, int size) throws Exception {
        for (int i = 0; i < 200 && shownIds(picker).size() < size; i++) {
            Thread.sleep(20);
        }
    }

    @Test
    void anAssistantWithAChoiceOfModelsGetsAModelDropdownThatNarrowsAsYouType() throws Exception {
        ChoosingAi ai = new ChoosingAi(new AiModelList(MODELS, Optional.empty()));
        FxExplainPane pane = onFx(() -> new FxExplainPane(ai, audit, "test.tool", null));
        ModelPicker picker = pane.modelPicker();
        waitForList(picker, 4);

        assertThat(shownIds(picker)).containsExactly("anthropic/claude-opus-5.5", "anthropic/claude-sonnet-5.6",
                "google/gemini-4-neon", "openai/gpt-6.2-astra");
        assertThat(onFx(picker::noteText)).isEmpty();

        onFx(() -> picker.filter().setText("gemini"));
        assertThat(shownIds(picker)).as("the current choice stays first").containsExactly(
                "anthropic/claude-opus-5.5", "google/gemini-4-neon");
        assertThat(ai.chosen()).as("narrowing doesn't choose").isEqualTo("anthropic/claude-opus-5.5");

        onFx(() -> picker.box().setValue(picker.box().getItems().get(1)));
        assertThat(ai.chosen()).isEqualTo("google/gemini-4-neon");
        assertThat(onFx(pane::getDisclosureText)).endsWith("to OpenRouter, for google/gemini-4-neon.");

        onFx(() -> pane.explain("dig example.com", PROMPT));
        awaitAuditEntry();
        assertThat(ai.askedWith).containsExactly("google/gemini-4-neon");
        assertThat(audit.recent()).singleElement().satisfies(e -> assertThat(e.details())
                .containsEntry("model", "google/gemini-4-neon").containsEntry("gateway", "OpenRouter"));
        assertThat(onFx(pane::getFooterText)).startsWith("Answered by google/gemini-4-neon through OpenRouter");
    }

    @Test
    void whenTheFullListCantBeLoadedItSaysSo() throws Exception {
        ChoosingAi ai = new ChoosingAi(new AiModelList(MODELS.subList(0, 2),
                Optional.of("The full model list couldn't be loaded (no answer from openrouter.ai), so only a short"
                        + " built-in list is shown.")));
        FxExplainPane pane = onFx(() -> new FxExplainPane(ai, audit, "test.tool", null));
        waitForList(pane.modelPicker(), 2);

        assertThat(onFx(pane.modelPicker()::noteText)).startsWith("The full model list couldn't be loaded");
        assertThat(shownIds(pane.modelPicker())).hasSize(2);
    }

    @Test
    void anAssistantWithAFixedModelHasNoDropdown() throws Exception {
        FxExplainPane pane = onFx(() -> new FxExplainPane(assistant(false, Optional.empty()), audit, "test.tool", null));

        assertThat(pane.modelPicker()).isNull();
        assertThat(onFx(pane::getDisclosureText))
                .isEqualTo("Fake (fake-1). Explaining sends the command and its output to Nobody.");
    }
}
