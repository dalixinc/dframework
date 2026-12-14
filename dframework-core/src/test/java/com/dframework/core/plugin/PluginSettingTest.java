package com.dframework.core.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PluginSettingTest {

    private static final PluginSetting SIZE = PluginSetting.whole("size", "Size", "How big.", 10, 1, 99);
    private static final PluginSetting MOOD = PluginSetting.choice("mood", "Mood", "How it feels.", "calm", Map.of("calm", "Calm"));
    private static final PluginSetting NAMES = PluginSetting.names("names", "Names", "Who.");

    private final Preferences node = Preferences.userRoot().node("com/dframework/test/setting-" + UUID.randomUUID());

    @AfterEach
    void cleanUp() throws Exception {
        node.removeNode();
    }

    @Test
    void savesOnlyWhatsAllowed() {
        assertThat(SIZE.read(node)).isEqualTo("10");
        assertThat(SIZE.save(node, " 42 ")).isTrue();
        assertThat(SIZE.read(node)).isEqualTo("42");
        for (String wrong : List.of("", "0", "100", "ten", "4.5", "99999999999999999999999")) {
            assertThat(SIZE.save(node, wrong)).as(wrong).isFalse();
        }
        assertThat(SIZE.read(node)).isEqualTo("42");
        assertThat(MOOD.save(node, "cross")).isFalse();
        assertThat(NAMES.save(node, "a, b")).isTrue();
        assertThat(NAMES.save(node, "x".repeat(Preferences.MAX_VALUE_LENGTH + 1))).isFalse();
        assertThat(NAMES.read(node)).isEqualTo("a, b");
    }

    @Test
    void somethingSavedThatIsntAllowedCountsAsTheDefault() {
        node.put("size", "500");
        node.put("mood", "cross");
        assertThat(SIZE.read(node)).isEqualTo("10");
        assertThat(MOOD.read(node)).isEqualTo("calm");
    }

    @Test
    void saysWhatsWrongInAFile() {
        assertThat(SIZE.problem(50L)).isEmpty();
        assertThat(SIZE.problem("50")).contains("it should be a whole number.");
        assertThat(SIZE.problem(500L)).contains("it should be a whole number from 1 to 99.");
        assertThat(MOOD.problem("cross")).contains("it can be calm.");
        assertThat(MOOD.problem(true)).isPresent();
        assertThat(NAMES.problem(List.of())).isEmpty();
        assertThat(NAMES.problem("a")).isPresent();
        assertThat(PluginSetting.namesFromFile("allow", "Allow", "What to offer.").problem(List.of())).isPresent();
    }
}
