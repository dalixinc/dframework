package com.dframework.core.ai;

import java.util.List;
import java.util.Optional;

/**
 * The models to choose between, and why the list is short when the full one
 * couldn't be loaded.
 *
 * @param models  the models, in the order to show them
 * @param problem empty when this is the full list; otherwise a sentence for the user
 */
public record AiModelList(List<AiModel> models, Optional<String> problem) {

    public AiModelList {
        models = List.copyOf(models);
    }
}
