package com.dframework.core.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class CommandSearchTest {

    private static final List<String> COMMANDS = List.of(
            "Theme › Primer Dark", "Theme › Dracula", "File › Exit", "DNS Dig › Run Lookup", "Go to › Calls");

    private static List<String> names(List<CommandSearch.Hit<String>> hits) {
        return hits.stream().map(CommandSearch.Hit::command).toList();
    }

    @Test
    void blankQueryListsRecentFirstThenAlphabetical() {
        CommandSearch<String> search = new CommandSearch<>(s -> s);
        search.remember("File › Exit");
        search.remember("Theme › Dracula");

        List<CommandSearch.Hit<String>> hits = search.search(" ", COMMANDS);

        assertThat(names(hits)).containsExactly("Theme › Dracula", "File › Exit",
                "DNS Dig › Run Lookup", "Go to › Calls", "Theme › Primer Dark");
        assertThat(hits.get(0).recent()).isTrue();
        assertThat(hits.get(2).recent()).isFalse();
        assertThat(hits.get(0).positions()).isEmpty();
    }

    @Test
    void queryRanksTheIntendedCommandFirstWithPositions() {
        CommandSearch<String> search = new CommandSearch<>(s -> s);

        List<CommandSearch.Hit<String>> hits = search.search("pdark", COMMANDS);

        assertThat(names(hits)).first().isEqualTo("Theme › Primer Dark");
        assertThat(search.search("zzz", COMMANDS)).isEmpty();
        int[] positions = search.search("lookup", COMMANDS).get(0).positions();
        assertThat(positions).hasSize(6);
        assertThat("DNS Dig › Run Lookup".substring(positions[0], positions[5] + 1)).isEqualTo("Lookup");
    }

    @Test
    void recentCommandsWinCloseCallsAndTheMemoryIsShort() {
        CommandSearch<String> search = new CommandSearch<>(s -> s);
        assertThat(names(search.search("theme", COMMANDS))).first().isEqualTo("Theme › Dracula");
        search.remember("Theme › Primer Dark");
        assertThat(names(search.search("theme", COMMANDS))).first().isEqualTo("Theme › Primer Dark");

        for (int i = 0; i < CommandSearch.MAX_RECENT + 2; i++) {
            search.remember("Command " + i);
        }
        assertThat(search.recent()).hasSize(CommandSearch.MAX_RECENT).first().isEqualTo("Command 6");
    }
}
