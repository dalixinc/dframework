package com.dframework.core.applet;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * The command a test run starts. Nothing is started here: whether these tests run on the class path or the module
 * path, the command starts the same Java with the same settings folders, the main class, and the file.
 */
class TestRunTest {

    @Test
    void startsThisJavaWithTheMainClassAndTheFile() {
        List<String> command = TestRun.command(Path.of("mine.json"), TestRunTest.class);

        assertThat(command.get(0)).isEqualTo(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        assertThat(command).anySatisfy(part -> assertThat(part).endsWith(TestRunTest.class.getName()));
        assertThat(command.subList(command.size() - 2, command.size()))
                .containsExactly("--applet", Path.of("mine.json").toAbsolutePath().toString());
    }

    @Test
    void passesOnWhereSettingsAreKept() {
        List<String> command = TestRun.command(Path.of("mine.json"), TestRunTest.class);

        // A demo started with a throwaway home must test-run with it too, not with someone's real settings.
        assertThat(command).contains("-Duser.home=" + System.getProperty("user.home"));
    }
}
