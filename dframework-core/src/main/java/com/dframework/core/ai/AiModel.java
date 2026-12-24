package com.dframework.core.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A model an assistant can be asked to use.
 *
 * @param id   what is sent in the request, e.g. "anthropic/claude-opus-5.5"
 * @param name what people call it, e.g. "Anthropic: Claude Opus 5.5"; the id when there is no other name
 */
public record AiModel(String id, String name) {

    public AiModel {
        Objects.requireNonNull(id, "id");
        name = name == null || name.isBlank() ? id : name;
    }

    /**
     * Whether every word of {@code typed} is part of the id or the name, with
     * capitals ignored: "opus 5.5" matches "anthropic/claude-opus-5.5". Blank
     * text matches every model.
     */
    public boolean matches(String typed) {
        String haystack = (id + " " + name).toLowerCase(Locale.ROOT);
        for (String word : typed.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            if (!word.isEmpty() && !haystack.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The models that match {@code typed}, in their order, always starting with
     * the one whose id is {@code keep}, so the current choice stays in view
     * however the list is narrowed.
     */
    public static List<AiModel> narrow(List<AiModel> models, String typed, String keep) {
        List<AiModel> narrowed = new ArrayList<>();
        models.stream().filter(m -> m.id().equals(keep)).findFirst()
                .ifPresentOrElse(narrowed::add, () -> {
                    if (keep != null && !keep.isBlank()) {
                        narrowed.add(new AiModel(keep, null));
                    }
                });
        for (AiModel model : models) {
            if (!model.id().equals(keep) && model.matches(typed)) {
                narrowed.add(model);
            }
        }
        return narrowed;
    }
}
