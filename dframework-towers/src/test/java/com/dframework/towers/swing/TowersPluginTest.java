package com.dframework.towers.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.towers.TowersInfo;

/** Adding to Towers as a Swing Cartridge. Its screen is tested in dframework-learning. */
class TowersPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/towers-" + UUID.randomUUID());
    private final DPluginHost host = new DPluginHost(AuditLog.inMemory(), settings);
    private final TowersPlugin plugin = new TowersPlugin();

    private static void onEdt(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    @AfterEach
    void forget() throws Exception {
        onEdt(host::disposeAll);
        settings.removeNode();
    }

    @Test
    void isLessonTwoUnderLearningSystem() {
        assertThat(plugin.id()).isEqualTo("com.dframework.towers");
        assertThat(plugin.name()).isEqualTo("Adding to Towers");
        assertThat(plugin.category()).isEqualTo("Learning System");
        assertThat(plugin.order()).isEqualTo(2);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(TowersInfo.ID);
    }

    @Test
    void opensAtAPartWhenAsked() throws Exception {
        onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            assertThat(pane.getView()).isPresent();
            assertThat(plugin.onRequest(Map.of("part", "3"))).isTrue();
            assertThat(plugin.onRequest(Map.of("part", "99"))).isFalse();
            assertThat(plugin.onRequest(Map.of("colour", "red"))).isFalse();
        });
    }
}
