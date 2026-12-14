package com.dframework.os;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The operations to offer on this computer, by category, each with whether it
 * can run. Those that can't are here too, so the screen can say why.
 *
 * @param categories in the order to show them
 * @param problems   what was wrong with the user's own files, in plain words
 */
public record OperationMenu(Map<String, List<Entry>> categories, List<String> problems) {

    /** One operation, and whether it can run here. */
    public record Entry(Operation operation, Commander.Readiness readiness) {

        /** Its title, so it reads well in a menu. */
        @Override
        public String toString() {
            return operation.title();
        }
    }

    /** Before anything has been read. */
    public static final OperationMenu NONE = new OperationMenu(Map.of(), List.of());

    public OperationMenu {
        categories = Collections.unmodifiableMap(new LinkedHashMap<>(categories));
        problems = List.copyOf(problems);
    }

    /**
     * The menu for {@code commander}'s computer. Looks for every program, so
     * call it off the user-interface thread.
     */
    public static OperationMenu of(OperationLibrary library, Commander commander) {
        Map<String, List<Entry>> categories = new LinkedHashMap<>();
        library.byCategory(commander.os()).forEach((category, operations) -> {
            List<Entry> entries = new ArrayList<>();
            operations.forEach(operation -> entries.add(new Entry(operation, commander.readiness(operation))));
            categories.put(category, List.copyOf(entries));
        });
        return new OperationMenu(categories, library.problems());
    }

    public Optional<Entry> find(String operationId) {
        return categories.values().stream().flatMap(List::stream)
                .filter(entry -> entry.operation().id().equals(operationId)).findFirst();
    }

    public int size() {
        return categories.values().stream().mapToInt(List::size).sum();
    }
}
