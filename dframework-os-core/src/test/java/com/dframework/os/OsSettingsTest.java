package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.os.OsSettings.Setting;

class OsSettingsTest {

    private final Preferences node = Preferences.userRoot().node("com/dframework/test/os-settings-" + UUID.randomUUID());
    private final OsSettings settings = new OsSettings(node);

    @AfterEach
    void cleanUp() throws Exception {
        node.removeNode();
    }

    @Test
    void savesOnlyWhatsAllowed() {
        assertThat(settings.limits()).isEqualTo(new Probe.Limits(20_000, 180));
        assertThat(settings.set(Setting.SECONDS, "60")).isTrue();
        for (String bad : new String[] {"", "4", "3601", "ten", "-5", "99999999999999"}) {
            assertThat(settings.set(Setting.SECONDS, bad)).as(bad).isFalse();
        }
        assertThat(new OsSettings(node).limits()).isEqualTo(new Probe.Limits(20_000, 60));
        settings.reset();
        assertThat(settings.get(Setting.SECONDS)).isEqualTo(180);
    }

    @Test
    void ignoresAnImpossibleSavedValue() {
        node.putInt("limit.seconds", 0);
        node.put("history.size", "lots");
        assertThat(settings.get(Setting.SECONDS)).isEqualTo(180);
        assertThat(settings.get(Setting.HISTORY)).isEqualTo(200);
    }
}
