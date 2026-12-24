package com.dframework.core.ai;

/**
 * Lets the user choose which model answers, for an assistant that offers
 * many, such as one that goes through OpenRouter. The choice is remembered,
 * so it holds the next time the application starts.
 */
public interface AiModelChoice {

    /**
     * The models to choose between. May take a while the first time, so call
     * it off the event thread. It doesn't fail: when the full list can't be
     * loaded it returns a short built-in one and says why.
     */
    AiModelList load();

    /** The id of the chosen model, the same as the assistant's {@link AiAssistant#model()}. */
    String chosen();

    /** Chooses the model with this id, and remembers it. */
    void choose(String id);
}
