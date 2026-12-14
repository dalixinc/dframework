package com.dframework.core.applet;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ConfiguredPreferencesTest {

    private final Preferences saved = Preferences.userRoot().node("com/dframework/test/configured-" + UUID.randomUUID());
    private final Preferences settings = new ConfiguredPreferences(saved, new PluginConfig(
            Map.of("seconds", 60L, "level", "look", "never", List.of("Disks", "a.b")), Set.of("level")));

    @AfterEach
    void cleanUp() throws Exception {
        saved.removeNode();
    }

    @Test
    void whatSomeoneChoseComesBeforeTheStartingValue() throws Exception {
        assertThat(settings.getInt("seconds", 180)).isEqualTo(60);
        assertThat(settings.get("never", "")).isEqualTo("Disks, a.b");
        assertThat(settings.get("other", "own")).isEqualTo("own");
        assertThat(saved.keys()).as("nothing is copied").isEmpty();

        settings.putInt("seconds", 90);
        assertThat(settings.getInt("seconds", 180)).isEqualTo(90);
        assertThat(saved.getInt("seconds", 0)).isEqualTo(90);
        settings.remove("seconds");
        assertThat(settings.getInt("seconds", 180)).isEqualTo(60);
    }

    @Test
    void aFixedValueCantBeChanged() {
        settings.put("level", "ask");
        assertThat(settings.get("level", "")).isEqualTo("look");
        assertThat(saved.get("level", "none")).isEqualTo("none");
        saved.put("level", "ask");
        assertThat(settings.get("level", "")).as("not even if it was saved before it was fixed").isEqualTo("look");
    }

    @Test
    void nodesInsideAreOnlyWhatsSaved() throws Exception {
        Preferences inside = settings.node("approved");
        inside.put("level", "yes");
        assertThat(inside.get("level", "")).isEqualTo("yes");
        assertThat(saved.node("approved").get("level", "")).isEqualTo("yes");
        inside.clear();
        assertThat(saved.node("approved").keys()).isEmpty();
    }
}
