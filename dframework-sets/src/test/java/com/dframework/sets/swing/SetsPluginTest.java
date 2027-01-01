package com.dframework.sets.swing;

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
import com.dframework.sets.SetsInfo;

/** Sets and Numbers as a Swing Cartridge. Its screen is tested in dframework-learning. */
class SetsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/sets-" + UUID.randomUUID());
    private final DPluginHost host = new DPluginHost(AuditLog.inMemory(), settings);
    private final SetsPlugin plugin = new SetsPlugin();

    private static void onEdt(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    @AfterEach
    void forget() throws Exception {
        onEdt(host::disposeAll);
        settings.removeNode();
    }

    @Test
    void isLessonOneUnderLearningSystem() {
        assertThat(plugin.id()).isEqualTo("com.dframework.sets");
        assertThat(plugin.name()).isEqualTo("Sets and Numbers");
        assertThat(plugin.category()).isEqualTo("Learning System");
        assertThat(plugin.order()).isEqualTo(1);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(SetsInfo.ID);
    }

    @Test
    void opensAtAPartWhenAsked() throws Exception {
        onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            assertThat(pane.getView()).isPresent();
            assertThat(plugin.onRequest(Map.of("part", "8"))).isTrue();
            assertThat(plugin.onRequest(Map.of("part", "99"))).isFalse();
            assertThat(plugin.onRequest(Map.of("colour", "red"))).isFalse();
        });
    }
}
