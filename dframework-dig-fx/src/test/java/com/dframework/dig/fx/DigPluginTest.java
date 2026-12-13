package com.dframework.dig.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.dig.DigCommand;
import com.dframework.dig.DigInfo;
import com.dframework.dig.DigOptions;
import com.dframework.dig.DigReport;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;

class DigPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/dig-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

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

    @AfterEach
    void cleanUp() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        settings.removeNode();
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    private DigView startView() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(new DigPlugin());
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (DigView) pane.getView().orElseThrow();
        });
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        List<FxPlugin> plugins = FxPluginHost.discover();

        assertThat(plugins).anySatisfy(p -> {
            assertThat(p).isInstanceOf(DigPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.dig");
            assertThat(p.name()).isEqualTo("DNS Dig");
            assertThat(p.iconUrl()).isNotNull();
        });
    }

    @Test
    void previewsTheCommandAndOffersItsCommands() throws Exception {
        DigView view = startView();

        onFx(() -> {
            assertThat(view.previewCommand()).isEqualTo("dig NAME A");
            assertThat(view.canExplain()).as("no assistant offered").isFalse();
            return null;
        });
        assertThat(host.getCommands()).extracting(PluginCommand::name)
                .containsExactly("Run Lookup", "Copy Command", "Show or Hide Under the Hood");
    }

    @Test
    void startsFromTheSettingsTheSwingPluginSaved() throws Exception {
        DigOptions saved = new DigOptions("gmail.com", "MX", "8.8.8.8", EnumSet.of(DigOptions.Flag.SHORT), 7);
        DigReport.save(settings.node(DigInfo.ID), saved);   // where the host keeps the plugin's settings

        DigView view = startView();

        onFx(() -> {
            assertThat(view.currentOptions()).isEqualTo(saved);
            assertThat(view.previewCommand()).isEqualTo(DigCommand.display(DigCommand.arguments(saved)));
            return null;
        });
    }

    @Test
    void aLookupIsRunAndAudited() throws Exception {
        assumeTrue(CommandRunner.locate(DigCommand.EXECUTABLE).isPresent(), "dig is not installed");
        // Ask a server that isn't there, so the test needs no network: dig times out after a second.
        DigReport.save(settings.node(DigInfo.ID),
                new DigOptions("example.com", "A", "127.0.0.1", EnumSet.noneOf(DigOptions.Flag.class), 1));
        CountDownLatch audited = new CountDownLatch(1);
        audit.addListener(e -> {
            if (e.action().equals(DigInfo.RUN_ACTION)) {
                audited.countDown();
            }
        });
        DigView view = startView();

        onFx(() -> {
            view.run();
            assertThat(view.isRunning()).isTrue();
            return null;
        });

        assertThat(audited.await(60, TimeUnit.SECONDS)).as("run recorded").isTrue();
        AuditLog.Entry entry = audit.recent(DigInfo.ID).stream()
                .filter(e -> e.action().equals(DigInfo.RUN_ACTION)).findFirst().orElseThrow();
        assertThat(entry.details()).containsEntry("command", "dig @127.0.0.1 example.com A +time=1");
        onFx(() -> {
            assertThat(view.isRunning()).isFalse();
            assertThat(view.statusText()).doesNotStartWith("Running");
            return null;
        });
    }
}
