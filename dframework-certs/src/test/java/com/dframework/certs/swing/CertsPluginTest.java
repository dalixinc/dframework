package com.dframework.certs.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.prefs.Preferences;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.certs.CertInfo;
import com.dframework.certs.CertInspector;
import com.dframework.certs.CertTarget;
import com.dframework.certs.CertsInfo;
import com.dframework.core.audit.AuditLog;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

class CertsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/certs-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);

    private static final Instant NOW = Instant.now();

    @AfterEach
    void forgetSettings() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        Preferences parent = settings.parent();
        settings.removeNode();
        if (parent.childrenNames().length == 0) {
            parent.removeNode();
        }
    }

    private static CertInfo cert(String name, String issuer, int daysLeft, boolean authority) {
        return new CertInfo("CN=" + name, name, "CN=" + issuer, issuer, NOW.minus(Duration.ofDays(30)),
                NOW.plus(Duration.ofDays(daysLeft)).plusSeconds(3600), "1A", "SHA256withECDSA", "EC 256",
                authority ? List.of() : List.of(name, "www." + name), "AA:BB", authority, name.equals(issuer),
                "-----BEGIN CERTIFICATE-----\nMIIB\n-----END CERTIFICATE-----\n");
    }

    private static CertInspector.Inspection inspection(Optional<CertInspector.Problem> problem, CertInfo... chain) {
        return new CertInspector.Inspection(new CertTarget("example.com", 443), List.of(chain),
                Optional.of(cert("Test Root", "Test Root", 3000, true)), "TLSv1.3", "TLS_AES_128_GCM_SHA256",
                problem, Optional.empty(), problem.isPresent() ? "PKIX path building failed" : "", NOW, 85);
    }

    private CertsView view() {
        DPluginPane pane = new DPluginHost(audit, settings).mount(new CertsPlugin(
                () -> new CertInspector(null, Duration.ofSeconds(2), Clock.systemUTC())));
        pane.start();
        assertThat(pane.isFailed()).isFalse();
        return (CertsView) pane.getView().orElseThrow();
    }

    private static void onEdt(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    private List<AuditLog.Entry> inspections() {
        return audit.recent(CertsInfo.ID).stream().filter(e -> e.action().equals(CertsInfo.INSPECT_ACTION)).toList();
    }

    @Test
    void isFoundByTheHostThroughItsServiceFile() {
        assertThat(DPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(CertsPlugin.class);
            assertThat(p.name()).isEqualTo("Certificate Inspector");
            assertThat(p.icon()).isNotNull();
        });
    }

    @Test
    void showsTheWholePathAndTheSelectedCertificatesDetails() throws Exception {
        CertsView[] view = new CertsView[1];
        onEdt(() -> {
            view[0] = view();
            view[0].show(inspection(Optional.empty(), cert("example.com", "Issuer CA", 80, false),
                    cert("Issuer CA", "Test Root", 900, true)));
        });
        assertThat(view[0].statusText()).startsWith("example.com:443 is trusted. Its certificate expires in 80 days");
        assertThat(view[0].connectionText()).isEqualTo("TLSv1.3 with TLS_AES_128_GCM_SHA256, in 85 ms");
        assertThat(view[0].chain().getRowCount()).as("the root, from the trust store, too").isEqualTo(3);
        assertThat(view[0].chain().getValueAt(0, 0)).isEqualTo("Server");
        assertThat(view[0].chain().getValueAt(1, 0)).isEqualTo("Intermediate");
        assertThat(view[0].chain().getValueAt(2, 0)).isEqualTo("Root (trusted, not sent)");
        assertThat(view[0].chain().getValueAt(0, 3)).isEqualTo("80 days left");
        assertThat(view[0].detail().getValueAt(0, 1)).as("the server's selected first").isEqualTo("Server");
        assertThat(view[0].detail().rows).extracting(java.util.Map.Entry::getKey).contains("For names", "SHA-256");

        onEdt(() -> view[0].select(1));
        assertThat(view[0].detail().getValueAt(1, 1)).isEqualTo("CN=Issuer CA");
        assertThat(inspections()).singleElement().satisfies(e -> assertThat(e.details())
                .containsEntry("command", "openssl s_client -connect example.com:443 -servername example.com -showcerts < /dev/null")
                .containsEntry("trusted", "true"));
    }

    @Test
    void saysWhyAChainIsntTrusted() throws Exception {
        CertsView[] view = new CertsView[1];
        onEdt(() -> {
            view[0] = view();
            view[0].show(inspection(Optional.of(CertInspector.Problem.UNTRUSTED),
                    cert("example.com", "Private CA", 80, false)));
        });
        assertThat(view[0].statusText()).startsWith("example.com:443 isn't trusted: it isn't signed by an authority");
    }

    @Test
    void inspectsInTheBackgroundAndRemembersTheAddress() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = probe.getLocalPort();
        }
        String address = "localhost:" + port;
        CertsView[] view = new CertsView[1];
        onEdt(() -> {
            view[0] = view();
            view[0].addressField().setText(address);
            view[0].inspect();
        });
        for (int i = 0; i < 500 && inspections().isEmpty(); i++) {
            Thread.sleep(10);
            onEdt(() -> { });
        }
        onEdt(() -> { });
        assertThat(view[0].statusText()).startsWith("Nothing at " + address);
        assertThat(view[0].isRunning()).isFalse();
        assertThat(inspections()).singleElement().satisfies(e -> assertThat(e.details())
                .containsEntry("outcome", "failed").containsEntry("failure", "refused"));
        assertThat(settings.node(CertsInfo.ID).get("address", "")).isEqualTo(address);
    }

    @Test
    void refusesWhatIsntAServerWithoutConnecting() throws Exception {
        CertsView[] view = new CertsView[1];
        onEdt(() -> {
            view[0] = view();
            view[0].addressField().setText("-connect");
            view[0].inspect();
        });
        assertThat(view[0].isRunning()).isFalse();
        assertThat(inspections()).isEmpty();
    }
}
