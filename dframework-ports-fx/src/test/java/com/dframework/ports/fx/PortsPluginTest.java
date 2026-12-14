package com.dframework.ports.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.ports.PortSocket;
import com.dframework.ports.PortWatch;
import com.dframework.ports.PortsInfo;
import com.dframework.ports.PortsReport;

class PortsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/ports-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final List<Map<String, String>> appManagerHeard = new ArrayList<>();

    private static final List<String> SS = List.of(
            "tcp LISTEN 0 4096 0.0.0.0:22 0.0.0.0:*",
            "tcp LISTEN 0 50 127.0.0.1:8000 0.0.0.0:* users:((\"python3\",pid=4321,fd=3))",
            "tcp ESTAB 0 0 192.168.1.5:50104 160.79.104.10:443 users:((\"brave\",pid=99,fd=33))");

    /** Stands in for App Manager: same id, hears the requests. */
    private final FxPlugin appManager = new FxPlugin() {
        public String id() { return PortsInfo.APP_MANAGER_ID; }
        public String name() { return "App Manager"; }
        public Node createView(FxPluginContext c) { return new Label(); }
        public boolean onRequest(Map<String, String> request) {
            appManagerHeard.add(request);
            return true;
        }
    };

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

    private static PortWatch canned(List<String> lines) {
        return new PortWatch(false, (command, env) -> new CommandRunner.Outcome(0, 3, false, false, lines),
                Clock.systemUTC());
    }

    private static PortWatch.Scan scan(List<String> lines) throws Exception {
        return canned(lines).scan();
    }

    /** Port Watch on an Outlook bar, with App Manager beside it or not. */
    private PortsView view(boolean withAppManager) throws Exception {
        return onFx(() -> {
            List<FxPlugin> plugins = withAppManager ? List.of(new PortsPlugin(() -> canned(SS)), appManager)
                    : List.of(new PortsPlugin(() -> canned(SS)));
            List<FxPluginPane> panes = host.addToOutlookBar(new DOutlookBar(), plugins, pane -> { });
            panes.get(0).start();
            assertThat(panes.get(0).isFailed()).as("view built").isFalse();
            return (PortsView) panes.get(0).getView().orElseThrow();
        });
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(PortsPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.ports");
            assertThat(p.iconId()).isEqualTo("port-watch");
        });
    }

    @Test
    void showsListeningPortsFirstAndConnectionsWhenAsked() throws Exception {
        PortWatch.Scan s = scan(SS);
        PortsView view = view(true);
        onFx(() -> {
            view.show(s, true);
            return null;
        });
        assertThat(view.shownSockets()).extracting(PortSocket::localPort).containsExactly(22, 8000);
        assertThat(view.statusText()).startsWith("2 ports listening, 1 connection.");

        onFx(() -> {
            view.listeningOnlySwitch().setSelected(false);
            return null;
        });
        assertThat(view.shownSockets()).extracting(PortSocket::program).containsExactly("", "python3", "brave");
        assertThat(settings.node(PortsInfo.ID).getBoolean("listeningOnly", true)).as("remembered").isFalse();
    }

    @Test
    void asksAppManagerAboutTheSelectedPortsProgram() throws Exception {
        PortWatch.Scan s = scan(SS);
        PortsView view = view(true);
        onFx(() -> {
            view.show(s, true);
            assertThat(view.isShowOwnerVisible()).isTrue();
            view.select(view.shownSockets().get(1));
            view.showSelectedOwner();
            return null;
        });
        assertThat(appManagerHeard).containsExactly(Map.of("pid", "4321", "program", "python3"));

        onFx(() -> {
            view.select(view.shownSockets().get(0));   // sshd: the system's, so no owner shown
            view.showSelectedOwner();
            return null;
        });
        assertThat(appManagerHeard).hasSize(1);
        assertThat(view.statusText()).isEqualTo(PortsReport.NO_OWNER);
    }

    @Test
    void hidesShowInAppManagerWhenThereIsNoAppManager() throws Exception {
        assertThat(view(false).isShowOwnerVisible()).isFalse();
    }

    @Test
    void pointsOutPortsThatStartListeningAndKeepsTheSelection() throws Exception {
        PortWatch.Scan before = scan(SS.subList(0, 1));
        PortWatch.Scan after = scan(SS);
        PortsView view = view(true);
        onFx(() -> {
            view.show(before, true);
            view.select(view.shownSockets().get(0));
            view.show(after, false);
            return null;
        });
        assertThat(view.statusText()).endsWith("New: python3 on 8000 (tcp).");
        assertThat(view.selected()).get().extracting(PortSocket::localPort).isEqualTo(22);
        assertThat(audit.recent(PortsInfo.ID)).filteredOn(e -> e.action().equals(PortsInfo.LIST_ACTION))
                .as("only the look that was asked for").hasSize(1);
    }

    @Test
    void refreshRunsTheEngineInTheBackgroundAndAuditsTheCommand() throws Exception {
        assumeTrue(PortWatch.isSupported(), "Port Watch is for Linux and Windows");
        PortsView view = view(true);
        onFx(() -> {
            view.refresh();
            return null;
        });
        for (int i = 0; i < 300 && view.shownSockets().isEmpty(); i++) {
            Thread.sleep(10);
            onFx(() -> null);
        }
        assertThat(view.shownSockets()).hasSize(2);
        assertThat(audit.recent(PortsInfo.ID)).filteredOn(e -> e.action().equals(PortsInfo.LIST_ACTION))
                .singleElement().satisfies(e -> assertThat(e.details()).containsEntry("command", "ss -tunapH"));
    }

    @Test
    void stopsWatchingWhenHidden() throws Exception {
        PortsView view = view(true);
        onFx(() -> {
            view.setWatching(true);
            assertThat(view.isWatching()).isTrue();
            view.onHide();
            assertThat(view.isWatching()).isFalse();
            return null;
        });
    }

    @Test
    void aFailedLookSaysWhy() throws Exception {
        PortWatch.Scan failed = new PortWatch.Scan(List.of(), Instant.now(), "ss -tunapH",
                new CommandRunner.Outcome(1, 3, false, false, List.of("ss: permission denied")));
        PortsView view = view(true);
        onFx(() -> {
            view.show(failed, true);
            return null;
        });
        assertThat(view.statusText()).isEqualTo("Couldn't list ports: ss: permission denied");
    }
}
