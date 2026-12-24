package com.dframework.core.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class AiModelTest {

    private static final AiModel OPUS = new AiModel("anthropic/claude-opus-5.5", "Anthropic: Claude Opus 5.5");
    private static final AiModel SONNET = new AiModel("anthropic/claude-sonnet-5.6", "Anthropic: Claude Sonnet 5.6");
    private static final AiModel GPT = new AiModel("openai/gpt-6.2-astra", "OpenAI: GPT-6.2 Astra");
    private static final List<AiModel> ALL = List.of(OPUS, SONNET, GPT);

    @Test
    void everyTypedWordMustBeInTheIdOrNameWithCapitalsIgnored() {
        assertThat(OPUS.matches("opus 5.5")).isTrue();
        assertThat(OPUS.matches("ANTHROPIC")).isTrue();
        assertThat(OPUS.matches("  ")).isTrue();
        assertThat(OPUS.matches("opus 5.6")).isFalse();
        assertThat(GPT.matches("astra openai")).isTrue();
    }

    @Test
    void narrowingKeepsTheCurrentChoiceFirst() {
        assertThat(AiModel.narrow(ALL, "openai", OPUS.id())).containsExactly(OPUS, GPT);
        assertThat(AiModel.narrow(ALL, "", SONNET.id())).containsExactly(SONNET, OPUS, GPT);
        assertThat(AiModel.narrow(ALL, "nothing like this", GPT.id())).containsExactly(GPT);
    }

    @Test
    void aChoiceNoLongerInTheListStillShows() {
        assertThat(AiModel.narrow(ALL, "openai", "someone/retired-model"))
                .containsExactly(new AiModel("someone/retired-model", null), GPT);
        assertThat(new AiModel("x/y", " ").name()).isEqualTo("x/y");
    }
}
