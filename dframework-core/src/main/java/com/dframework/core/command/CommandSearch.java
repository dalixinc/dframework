package com.dframework.core.command;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * The ranking behind DFramework's command palettes, in Swing and JavaFX
 * alike: fuzzy matching with {@link FuzzyMatcher}, and a short memory of
 * recently run commands.
 * <ul>
 * <li>A <b>blank query</b> lists the recent commands first, most recent at the
 * top, then the rest in alphabetical order.
 * <li>A <b>query</b> lists the commands that match, best first. Recent
 * commands get a small bonus, and ties go to the shorter text.
 * </ul>
 * Commands are told apart by their search text (such as
 * "Theme › Dracula"), so a command rebuilt each time the palette opens is
 * still recognised as recent.
 *
 * @param <C> the toolkit's command type
 */
public final class CommandSearch<C> {

    /** One result. {@code positions} index the matched characters of the search text; empty for a blank query. */
    public record Hit<C>(C command, int[] positions, boolean recent) {
    }

    /** How many recent commands are remembered. */
    public static final int MAX_RECENT = 5;
    private static final double RECENT_BONUS = 3;

    private final Function<? super C, String> searchText;
    private final Deque<String> recent = new ArrayDeque<>();

    /** @param searchText what a command is matched by, e.g. "category › name" */
    public CommandSearch(Function<? super C, String> searchText) {
        this.searchText = Objects.requireNonNull(searchText, "searchText");
    }

    /** {@code commands} ranked for {@code query}, best first. */
    public List<Hit<C>> search(String query, List<? extends C> commands) {
        List<Hit<C>> results = new ArrayList<>();
        if (query == null || query.isBlank()) {
            for (String key : recent) {
                commands.stream().filter(c -> searchText.apply(c).equals(key)).findFirst()
                        .ifPresent(c -> results.add(new Hit<>(c, new int[0], true)));
            }
            commands.stream()
                    .filter(c -> !recent.contains(searchText.apply(c)))
                    .sorted(Comparator.comparing(searchText, String.CASE_INSENSITIVE_ORDER))
                    .forEach(c -> results.add(new Hit<>(c, new int[0], false)));
            return results;
        }
        record Scored<C>(Hit<C> hit, double score, int length) {
        }
        List<Scored<C>> scored = new ArrayList<>();
        for (C command : commands) {
            String text = searchText.apply(command);
            FuzzyMatcher.Match match = FuzzyMatcher.match(query, text);
            if (match != null) {
                boolean isRecent = recent.contains(text);
                scored.add(new Scored<>(new Hit<>(command, match.positions(), isRecent),
                        match.score() + (isRecent ? RECENT_BONUS : 0), text.length()));
            }
        }
        scored.sort(Comparator.comparingDouble((Scored<C> s) -> s.score()).reversed()
                .thenComparingInt(Scored::length));
        scored.forEach(s -> results.add(s.hit()));
        return results;
    }

    /** Notes that {@code command} was run, so it ranks as recent. */
    public void remember(C command) {
        String key = searchText.apply(command);
        recent.remove(key);
        recent.addFirst(key);
        while (recent.size() > MAX_RECENT) {
            recent.removeLast();
        }
    }

    /** The recent commands' search texts, most recent first. */
    public List<String> recent() {
        return List.copyOf(recent);
    }
}
