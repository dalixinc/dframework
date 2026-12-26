package com.dframework.core.applet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Finding and starting an App Deck that runs as its own application. */
class StandaloneDeckTest {

    private final StandaloneDeck deck = new StandaloneDeck("test-deck-" + ProcessHandle.current().pid(), "Test Deck",
            "com.example.Main");

    @AfterEach
    void forget() {
        System.clearProperty(deck.property());
    }

    @Test
    void itsClassPathComesFromItsProperty() {
        assertThat(deck.property()).isEqualTo("dframework.deck." + deck.id() + ".path");
        System.setProperty(deck.property(), "a.jar" + java.io.File.pathSeparator + "b.jar");
        assertThat(deck.classPath(StandaloneDeckTest.class)).contains("a.jar" + java.io.File.pathSeparator + "b.jar");
    }

    @Test
    void itsCommandIsThisJavaWithTheClassPathAndMainClass() {
        assertThat(deck.command("x.jar")).containsExactly(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", "x.jar", "com.example.Main");
    }

    @Test
    void itsArgumentsComeAfterTheMainClass() {
        assertThat(deck.command("x.jar", List.of("--open"))).endsWith("com.example.Main", "--open");
    }

    @Test
    void notInstalledSaysSo() {
        assertThat(deck.classPath(StandaloneDeckTest.class)).isEmpty();
        assertThatThrownBy(() -> deck.start(StandaloneDeckTest.class)).isInstanceOf(IOException.class)
                .hasMessageContaining("Test Deck isn't installed").hasMessageContaining(deck.property());
    }
}
