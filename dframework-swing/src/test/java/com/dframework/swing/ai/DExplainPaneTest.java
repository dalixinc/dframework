package com.dframework.swing.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.prefs.Preferences;

import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiModel;
import com.dframework.core.ai.AiModelChoice;
import com.dframework.core.ai.AiModelList;
import com.dframework.core.ai.AiPrompt;
import com.dframework.core.audit.AuditLog;

/** Drives the explanation panel with stand-in assistants; nothing leaves the machine. */
class DExplainPaneTest {

    private final AuditLog audit = AuditLog.inMemory();
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/" + UUID.randomUUID());

    @AfterEach
    void forgetSettings() throws Exception {
        Preferences parent = settings.parent();
        settings.removeNode();
        if (parent.childrenNames().length == 0) {
            parent.removeNode();
        }
    }

    /** A stand-in assistant: streams the given pieces, or throws, or isn't set up. */
    private record FakeAi(List<String> pieces, AiException failure, String hint) implements AiAssistant {
        public String name() { return "Fake"; }
        public String model() { return "fake-model-1"; }
        public String provider() { return "Nobody"; }
        public Optional<String> setupHint() { return Optional.ofNullable(hint); }
        public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) throws AiException {
            if (failure != null) {
                throw failure;
            }
            pieces.forEach(onText);
            return new AiAnswer(String.join("", pieces), "fake-model-1", 120, 30, "end_turn", 5);
        }
    }

    private static final AiPrompt PROMPT = new AiPrompt("Explain.", "Explain this.");

    private DExplainPane pane(AiAssistant ai) {
        return new DExplainPane(ai, audit, "test.tool", settings);
    }

    private static String answerText(DExplainPane panel) {
        return firstTextArea(panel).getText();
    }

    private static JTextArea firstTextArea(Container c) {
        for (Component k : c.getComponents()) {
            if (k instanceof JTextArea area) {
                return area;
            }
            if (k instanceof Container cc) {
                JTextArea found = firstTextArea(cc);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void waitUntilIdle(DExplainPane panel) throws Exception {
        for (int i = 0; i < 100; i++) {
            boolean[] running = new boolean[1];
            SwingUtilities.invokeAndWait(() -> running[0] = panel.isRunning());
            if (!running[0]) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("explanation never finished");
    }

    @Test
    void showsTheStreamedExplanationAndAuditsIt() throws Exception {
        DExplainPane[] panel = new DExplainPane[1];
        SwingUtilities.invokeAndWait(() -> {
            panel[0] = pane(new FakeAi(List.of("gmail.com uses ", "five mail servers."), null, null));
            panel[0].explain("dig gmail.com MX", PROMPT);
        });
        waitUntilIdle(panel[0]);

        assertThat(answerText(panel[0])).isEqualTo("gmail.com uses five mail servers.");
        assertThat(audit.recent()).singleElement().satisfies(e -> {
            assertThat(e.action()).isEqualTo("explain");
            Map<String, String> d = e.details();
            assertThat(d).containsEntry("command", "dig gmail.com MX").containsEntry("outcome", "ok")
                    .containsEntry("model", "fake-model-1").containsEntry("inputTokens", "120").containsEntry("outputTokens", "30");
        });
    }

    @Test
    void whenNotSetUpItShowsHowAndSendsNothing() throws Exception {
        DExplainPane[] panel = new DExplainPane[1];
        SwingUtilities.invokeAndWait(() -> {
            panel[0] = pane(new FakeAi(List.of(), null, "Set FAKE_KEY first."));
            panel[0].explain("dig example.com A", PROMPT);
        });

        assertThat(panel[0].isRunning()).isFalse();
        assertThat(answerText(panel[0])).isEqualTo("Set FAKE_KEY first.");
        assertThat(audit.recent()).as("nothing was sent, so nothing to audit").isEmpty();
    }

    @Test
    void failuresAreShownAndAudited() throws Exception {
        AiException rateLimited = new AiException(AiException.Kind.RATE_LIMITED, "Busy, try again shortly.", null);
        DExplainPane[] panel = new DExplainPane[1];
        SwingUtilities.invokeAndWait(() -> {
            panel[0] = pane(new FakeAi(List.of(), rateLimited, null));
            panel[0].explain("dig example.com A", PROMPT);
        });
        waitUntilIdle(panel[0]);

        assertThat(answerText(panel[0])).contains("Busy, try again shortly.");
        assertThat(audit.recent()).singleElement().satisfies(e ->
                assertThat(e.details()).containsEntry("outcome", "rate_limited"));
    }

    /** A stand-in for an assistant that offers many models, as OpenRouter does. */
    private static final class ChoosingAi implements AiAssistant, AiModelChoice {
        private final AiModelList list;
        private String chosen = "anthropic/claude-opus-5.5";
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
            onText.accept("ok");
            return new AiAnswer("ok", chosen, 10, 2, "end_turn", 5);
        }
    }

    private static final List<AiModel> MODELS = List.of(
            new AiModel("anthropic/claude-opus-5.5", "Anthropic: Claude Opus 5.5"),
            new AiModel("anthropic/claude-sonnet-5.6", "Anthropic: Claude Sonnet 5.6"),
            new AiModel("google/gemini-4-neon", "Google: Gemini 4 Neon"),
            new AiModel("openai/gpt-6.2-astra", "OpenAI: GPT-6.2 Astra"));

    private static List<String> shownIds(ModelPicker picker) throws Exception {
        List<String> ids = new java.util.ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            for (int i = 0; i < picker.box().getItemCount(); i++) {
                ids.add(picker.box().getItemAt(i).id());
            }
        });
        return ids;
    }

    private static void waitForList(ModelPicker picker, int size) throws Exception {
        for (int i = 0; i < 100 && shownIds(picker).size() < size; i++) {
            Thread.sleep(20);
        }
    }

    @Test
    void anAssistantWithAChoiceOfModelsGetsAModelDropdownThatNarrowsAsYouType() throws Exception {
        ChoosingAi ai = new ChoosingAi(new AiModelList(MODELS, Optional.empty()));
        DExplainPane[] panel = new DExplainPane[1];
        SwingUtilities.invokeAndWait(() -> panel[0] = pane(ai));
        ModelPicker picker = panel[0].modelPicker();
        waitForList(picker, 4);

        assertThat(shownIds(picker)).containsExactly("anthropic/claude-opus-5.5", "anthropic/claude-sonnet-5.6",
                "google/gemini-4-neon", "openai/gpt-6.2-astra");
        assertThat(picker.noteText()).isEmpty();

        SwingUtilities.invokeAndWait(() -> picker.filter().setText("gemini"));
        assertThat(shownIds(picker)).as("the current choice stays first").containsExactly(
                "anthropic/claude-opus-5.5", "google/gemini-4-neon");
        assertThat(ai.chosen()).as("narrowing doesn't choose").isEqualTo("anthropic/claude-opus-5.5");

        SwingUtilities.invokeAndWait(() -> picker.box().setSelectedIndex(1));
        assertThat(ai.chosen()).isEqualTo("google/gemini-4-neon");
        assertThat(panel[0].disclosureText()).endsWith("to OpenRouter, for google/gemini-4-neon.");
        assertThat(picker.filter().getText()).isEmpty();
        assertThat(shownIds(picker)).first().isEqualTo("google/gemini-4-neon");

        SwingUtilities.invokeAndWait(() -> panel[0].explain("dig example.com", PROMPT));
        waitUntilIdle(panel[0]);
        assertThat(ai.askedWith).containsExactly("google/gemini-4-neon");
        assertThat(audit.recent()).singleElement().extracting(e -> e.details()).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP).containsEntry("model", "google/gemini-4-neon")
                .containsEntry("gateway", "OpenRouter");
    }

    @Test
    void whenTheFullListCantBeLoadedItSaysSo() throws Exception {
        ChoosingAi ai = new ChoosingAi(new AiModelList(MODELS.subList(0, 2),
                Optional.of("The full model list couldn't be loaded (no answer from openrouter.ai), so only a short"
                        + " built-in list is shown.")));
        DExplainPane[] panel = new DExplainPane[1];
        SwingUtilities.invokeAndWait(() -> panel[0] = pane(ai));
        waitForList(panel[0].modelPicker(), 2);
        SwingUtilities.invokeAndWait(() -> { });

        assertThat(panel[0].modelPicker().noteText()).startsWith("The full model list couldn't be loaded");
        assertThat(shownIds(panel[0].modelPicker())).hasSize(2);
    }

    @Test
    void anAssistantWithAFixedModelHasNoDropdown() throws Exception {
        DExplainPane[] panel = new DExplainPane[1];
        SwingUtilities.invokeAndWait(() -> panel[0] = pane(new FakeAi(List.of("x"), null, null)));

        assertThat(panel[0].modelPicker()).isNull();
        assertThat(panel[0].disclosureText()).isEqualTo("Fake (fake-model-1). Explaining sends the command and its output to Nobody.");
    }
}
