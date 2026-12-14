package com.dframework.ports.swing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.prefs.Preferences;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.ports.PortSocket;
import com.dframework.ports.PortWatch;
import com.dframework.ports.PortsInfo;
import com.dframework.ports.PortsReport;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.swing.plugin.PluginContext;

class PortsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/ports-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final List<Map<String, String>> appManagerHeard = new ArrayList<>();

    private static final List<String> SS = List.of(
            "tcp LISTEN 0 4096 0.0.0.0:22 0.0.0.0:*",
            "tcp LISTEN 0 50 127.0.0.1:8000 0.0.0.0:* users:((\"python3\",pid=4321,fd=3))",
            "tcp ESTAB 0 0 192.168.1.5:50104 160.79.104.10:443 users:((\"brave\",pid=99,fd=33))");

    /** Stands in for App Manager: same id, hears the requests. */
    private final DPlugin appManager = new DPlugin() {
        public String id() { return PortsInfo.APP_MANAGER_ID; }
        public String name() { return "App Manager"; }
        public JComponent createView(PluginContext c) { return new JLabel(); }
        public boolean onRequest(Map<String, String> request) {
            appManagerHeard.add(request);
            return true;
        }
    };

    @AfterEach
    void forgetSettings() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        Preferences parent = settings.parent();
        settings.removeNode();
        if (parent.childrenNames().length == 0) {
            parent.removeNode();
        }
    }

    private static PortWatch canned(List<String> lines) {
        return new PortWatch(false, (command, env) -> new CommandRunner.Outcome(0, 3, false, false, lines),
                Clock.systemUTC());
    }

    private static PortWatch.Scan scan(List<String> lines) throws Exception {
        return canned(lines).scan();
    }

    private static void onEdt(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    /** Port Watch on an Outlook bar, with App Manager beside it or not. */
    private PortsView view(boolean withAppManager) {
        List<DPlugin> plugins = withAppManager ? List.of(new PortsPlugin(() -> canned(SS)), appManager)
                : List.of(new PortsPlugin(() -> canned(SS)));
        List<DPluginPane> panes = host.addToOutlookBar(new DOutlookBar(), plugins, pane -> { });
        panes.get(0).start();
        assertThat(panes.get(0).isFailed()).isFalse();
        return (PortsView) panes.get(0).getView().orElseThrow();
    }

    @Test
    void isFoundByTheHostThroughItsServiceFile() {
        assertThat(DPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(PortsPlugin.class);
            assertThat(p.name()).isEqualTo("Port Watch");
            assertThat(p.icon()).isNotNull();
        });
    }

    @Test
    void showsListeningPortsFirstAndConnectionsWhenAsked() throws Exception {
        PortWatch.Scan s = scan(SS);
        PortsView[] view = new PortsView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].show(s, true);
        });
        assertThat(view[0].shownSockets()).extracting(PortSocket::localPort).containsExactly(22, 8000);
        assertThat(view[0].statusText()).startsWith("2 ports listening, 1 connection.");

        onEdt(() -> view[0].listeningOnlySwitch().doClick());
        assertThat(view[0].shownSockets()).extracting(PortSocket::program).containsExactly("", "python3", "brave");
        assertThat(settings.node(PortsInfo.ID).getBoolean("listeningOnly", true))
                .as("remembered").isFalse();
    }

    @Test
    void asksAppManagerAboutTheSelectedPortsProgram() throws Exception {
        PortWatch.Scan s = scan(SS);
        PortsView[] view = new PortsView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].show(s, true);
            assertThat(view[0].isShowOwnerVisible()).isTrue();
            view[0].select(view[0].shownSockets().get(1));
            view[0].showSelectedOwner();
        });
        assertThat(appManagerHeard).containsExactly(Map.of("pid", "4321", "program", "python3"));

        onEdt(() -> {
            view[0].select(view[0].shownSockets().get(0));   // sshd: the system's, so no owner shown
            view[0].showSelectedOwner();
        });
        assertThat(appManagerHeard).hasSize(1);
        assertThat(view[0].statusText()).isEqualTo(PortsReport.NO_OWNER);
    }

    @Test
    void hidesShowInAppManagerWhenThereIsNoAppManager() throws Exception {
        onEdt(() -> assertThat(view(false).isShowOwnerVisible()).isFalse());
    }

    @Test
    void pointsOutPortsThatStartListeningAndKeepsTheSelection() throws Exception {
        PortWatch.Scan before = scan(SS.subList(0, 1));
        PortWatch.Scan after = scan(SS);
        PortsView[] view = new PortsView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].show(before, true);
            view[0].select(view[0].shownSockets().get(0));
            view[0].show(after, false);
        });
        assertThat(view[0].statusText()).endsWith("New: python3 on 8000 (tcp).");
        assertThat(view[0].selected()).get().extracting(PortSocket::localPort).isEqualTo(22);
        assertThat(audit.recent(PortsInfo.ID)).filteredOn(e -> e.action().equals(PortsInfo.LIST_ACTION))
                .as("only the look that was asked for").hasSize(1);
    }

    @Test
    void refreshRunsTheEngineInTheBackgroundAndAuditsTheCommand() throws Exception {
        assumeTrue(PortWatch.isSupported(), "Port Watch is for Linux and Windows");
        PortsView[] view = new PortsView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].refresh();
        });
        for (int i = 0; i < 300 && view[0].shownSockets().isEmpty(); i++) {
            Thread.sleep(10);
            onEdt(() -> { });
        }
        assertThat(view[0].shownSockets()).hasSize(2);
        assertThat(audit.recent(PortsInfo.ID)).filteredOn(e -> e.action().equals(PortsInfo.LIST_ACTION))
                .singleElement().satisfies(e -> assertThat(e.details()).containsEntry("command", "ss -tunapH"));
    }

    @Test
    void stopsWatchingWhenHidden() throws Exception {
        PortsView[] view = new PortsView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].setWatching(true);
            assertThat(view[0].isWatching()).isTrue();
            view[0].onHide();
            assertThat(view[0].isWatching()).isFalse();
        });
    }

    @Test
    void aFailedLookSaysWhy() throws Exception {
        PortWatch.Scan failed = new PortWatch.Scan(List.of(), Instant.now(), "ss -tunapH",
                new CommandRunner.Outcome(1, 3, false, false, List.of("ss: permission denied")));
        PortsView[] view = new PortsView[1];
        onEdt(() -> {
            view[0] = view(true);
            view[0].show(failed, true);
        });
        assertThat(view[0].statusText()).isEqualTo("Couldn't list ports: ss: permission denied");
    }
}
