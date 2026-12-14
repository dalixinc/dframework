package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InputRuleTest {

    private static final List<InputRule> ALL = List.of(new InputRule.Number(1, 100), new InputRule.Name(),
            new InputRule.Drive(), new InputRule.Folder(), new InputRule.Choice(List.of("System", "-x")));

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "-x", " -rf", "--user", "a\nb", "/tmp\n", "a\u0000", "/a\u202Eb", "\u200B5"})
    void noRuleAllowsTheseWhateverElseItAllows(String text) {
        // A trailing line end is only spacing, and is taken off.
        for (InputRule rule : ALL) {
            if (!(rule instanceof InputRule.Folder && text.equals("/tmp\n"))) {
                assertThat(rule.problem(text)).as(rule + " given " + text).isPresent();
            }
        }
        assertThat(new InputRule.Folder().clean("/tmp\n")).isEqualTo("/tmp");
    }

    @Test
    void numbersStayInTheirRange() {
        InputRule rule = new InputRule.Number(1, 100);
        assertThat(List.of("1", "100", " 50 ")).allMatch(text -> rule.problem(text).isEmpty());
        assertThat(List.of("0", "101", "1.5", "1e3", "99999999999999", "ten")).allMatch(text -> rule.problem(text).isPresent());
        assertThat(rule.validator().validate("0")).contains("Type a whole number from 1 to 100.");
    }

    @Test
    void namesAreWhatServicesAndProgramsAreCalled() {
        InputRule rule = new InputRule.Name();
        assertThat(List.of("cron", "getty@tty1.service", "dev-disk-by\\x2duuid.swap", "g++", "Café")).allMatch(t -> rule.problem(t).isEmpty());
        assertThat(List.of("a b", "a;b", "$(id)", "a'b", "*", "a|b", "a/b")).allMatch(t -> rule.problem(t).isPresent());
    }

    @Test
    void drivesAndFolders() {
        assertThat(List.of("Q", "q", "q:", "Q:\\")).allMatch(t -> new InputRule.Drive().clean(t).equals("Q")
                && new InputRule.Drive().problem(t).isEmpty());
        assertThat(List.of("QQ", "1", "Q:\\dir")).allMatch(t -> new InputRule.Drive().problem(t).isPresent());
        assertThat(List.of("/", "/home/dale/My Files", "C:\\Users")).allMatch(t -> new InputRule.Folder().problem(t).isEmpty());
        assertThat(List.of("home", "~", "../x", "C:")).allMatch(t -> new InputRule.Folder().problem(t).isPresent());
    }
}
