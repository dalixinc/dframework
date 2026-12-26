package com.dframework.tracker.page;

import com.dframework.tracker.data.Choice;
import java.util.ArrayList;
import java.util.List;

/** Small helpers for choice lists. */
final class Picks {

    private Picks() {
    }

    /** The list with a first entry of id 0, such as "Everyone" or "" for none. */
    static List<Choice> first(String text, List<Choice> choices) {
        List<Choice> all = new ArrayList<>(choices.size() + 1);
        all.add(new Choice(0, text));
        all.addAll(choices);
        return all;
    }

    /** The list, with this one added if it isn't there, so a record's old choice still shows. */
    static List<Choice> keeping(List<Choice> choices, int id, String text) {
        if (id == 0 || choices.stream().anyMatch(choice -> choice.id() == id)) {
            return choices;
        }
        List<Choice> all = new ArrayList<>(choices);
        all.add(new Choice(id, text));
        return all;
    }
}
