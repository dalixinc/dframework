package com.dframework.ai;

import java.util.Optional;
import java.util.function.Consumer;

import com.dframework.core.ai.AiAnswer;
import com.dframework.core.ai.AiAssistant;
import com.dframework.core.ai.AiException;
import com.dframework.core.ai.AiModelChoice;
import com.dframework.core.ai.AiPrompt;

/**
 * The assistant {@link AiAssistant#discover()} finds: {@link OpenRouterAssistant}
 * when the {@code OPENROUTER_API_KEY} environment variable is set, otherwise
 * {@link ClaudeAssistant}, unchanged. The choice is made once, when it is
 * created, as the variables are read when the application starts.
 *
 * <p>When neither has a key, its setup hint names both variables, and nothing
 * is sent.
 */
public final class AutoAssistant implements AiAssistant {

    private final AiAssistant chosen;

    /** Chooses from the environment; found by {@link AiAssistant#discover()}. */
    public AutoAssistant() {
        this(new OpenRouterAssistant(), ClaudeAssistant::new);
    }

    /** For tests: OpenRouter if {@code openRouter} has a key, otherwise what {@code claude} makes. */
    AutoAssistant(OpenRouterAssistant openRouter, java.util.function.Supplier<AiAssistant> claude) {
        this.chosen = openRouter.hasKey() ? openRouter : claude.get();
    }

    /** The assistant in use. */
    public AiAssistant chosen() {
        return chosen;
    }

    @Override
    public String name() {
        return chosen.name();
    }

    @Override
    public String model() {
        return chosen.model();
    }

    @Override
    public String provider() {
        return chosen.provider();
    }

    @Override
    public Optional<String> gateway() {
        return chosen.gateway();
    }

    @Override
    public Optional<AiModelChoice> modelChoice() {
        return chosen.modelChoice();
    }

    @Override
    public Optional<String> setupHint() {
        return chosen.setupHint().map(ignored -> "To use Explain with AI, set the " + OpenRouterAssistant.KEY_VARIABLE
                + " environment variable to an OpenRouter key, or ANTHROPIC_API_KEY to an Anthropic key"
                + " (or run \"ant auth login\"), then restart the application.");
    }

    @Override
    public AiAnswer ask(AiPrompt prompt, Consumer<String> onText) throws AiException {
        Optional<String> hint = setupHint();
        if (hint.isPresent()) {
            throw new AiException(AiException.Kind.NOT_CONFIGURED, hint.get(), null);
        }
        return chosen.ask(prompt, onText);
    }
}
