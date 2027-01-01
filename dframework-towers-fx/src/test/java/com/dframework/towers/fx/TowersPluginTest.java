package com.dframework.towers.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.towers.TowersInfo;

/** Adding to Towers as a JavaFX Cartridge. Its screen is tested in dframework-learning-fx. */
class TowersPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/towers-fx-" + UUID.randomUUID());
    private final FxPluginHost host = new FxPluginHost(AuditLog.inMemory(), settings);
    private final TowersPlugin plugin = new TowersPlugin();

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    private static void onFx(Runnable work) throws Exception {
        FutureTask<Void> task = new FutureTask<>(work, null);
        Platform.runLater(task);
        task.get(60, TimeUnit.SECONDS);
    }

    @AfterEach
    void forget() throws Exception {
        onFx(host::disposeAll);
        settings.removeNode();
    }

    @Test
    void isLessonTwoUnderLearningSystem() {
        assertThat(plugin.id()).isEqualTo("com.dframework.towers");
        assertThat(plugin.name()).isEqualTo("Adding to Towers");
        assertThat(plugin.category()).isEqualTo("Learning System");
        assertThat(plugin.order()).isEqualTo(2);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).extracting(FxPlugin::id).contains(TowersInfo.ID);
    }

    @Test
    void opensAtAPartWhenAsked() throws Exception {
        onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            assertThat(pane.getView()).isPresent();
            assertThat(plugin.onRequest(Map.of("part", "3"))).isTrue();
            assertThat(plugin.onRequest(Map.of("part", "99"))).isFalse();
            assertThat(plugin.onRequest(Map.of("colour", "red"))).isFalse();
        });
    }
}
