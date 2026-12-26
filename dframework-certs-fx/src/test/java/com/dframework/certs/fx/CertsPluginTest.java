package com.dframework.certs.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.certs.CertInfo;
import com.dframework.certs.CertInspector;
import com.dframework.certs.CertTarget;
import com.dframework.certs.CertsInfo;
import com.dframework.core.audit.AuditLog;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;

class CertsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/certs-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

    private static final Instant NOW = Instant.now();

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

    private static CertInfo cert(String name, String issuer, int daysLeft, boolean authority) {
        return new CertInfo("CN=" + name, name, "CN=" + issuer, issuer, NOW.minus(Duration.ofDays(30)),
                NOW.plus(Duration.ofDays(daysLeft)).plusSeconds(3600), "1A", "SHA256withECDSA", "EC 256",
                authority ? List.of() : List.of(name), "AA:BB", authority, name.equals(issuer), "PEM");
    }

    private static CertInspector.Inspection inspection(Optional<CertInspector.Problem> problem, CertInfo... chain) {
        return new CertInspector.Inspection(new CertTarget("example.com", 443), List.of(chain),
                Optional.of(cert("Test Root", "Test Root", 3000, true)), "TLSv1.3", "TLS_AES_128_GCM_SHA256",
                problem, Optional.empty(), "", NOW, 85);
    }

    private CertsView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(new CertsPlugin(
                    () -> new CertInspector(null, Duration.ofSeconds(2), Clock.systemUTC())));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (CertsView) pane.getView().orElseThrow();
        });
    }

    private List<AuditLog.Entry> inspections() {
        return audit.recent(CertsInfo.ID).stream().filter(e -> e.action().equals(CertsInfo.INSPECT_ACTION)).toList();
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(CertsPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.certs");
            assertThat(p.iconId()).isEqualTo("certificate-inspector");
        });
    }

    @Test
    void showsTheWholePathAndTheSelectedCertificatesDetails() throws Exception {
        CertsView view = view();
        onFx(() -> {
            view.show(inspection(Optional.empty(), cert("example.com", "Issuer CA", 80, false),
                    cert("Issuer CA", "Test Root", 900, true)));
            return null;
        });
        assertThat(view.statusText()).startsWith("example.com:443 is trusted. Its certificate expires in 80 days");
        assertThat(view.connectionText()).isEqualTo("TLSv1.3 with TLS_AES_128_GCM_SHA256, in 85 ms");
        assertThat(view.chainRows()).hasSize(3);
        assertThat(view.role(2)).isEqualTo("Root (trusted, not sent)");
        assertThat(view.detailRows().get(0)).isEqualTo(Map.entry("Role", "Server"));

        onFx(() -> {
            view.select(1);
            return null;
        });
        assertThat(view.detailRows().get(1)).isEqualTo(Map.entry("Issued to", "CN=Issuer CA"));
        assertThat(inspections()).singleElement().satisfies(e -> assertThat(e.details())
                .containsEntry("trusted", "true"));
    }

    @Test
    void inspectsInTheBackgroundAndRemembersTheAddress() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = probe.getLocalPort();
        }
        String address = "localhost:" + port;
        CertsView view = view();
        onFx(() -> {
            view.addressField().setText(address);
            view.inspect();
            return null;
        });
        // Generous, as in onFx: a busy parallel build can make even a refused connection take seconds.
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while ((inspections().isEmpty() || view.isRunning()) && System.nanoTime() < deadline) {
            Thread.sleep(10);
            onFx(() -> null);
        }
        onFx(() -> null);   // the entry is recorded just before the status is shown
        assertThat(view.statusText()).startsWith("Nothing at " + address);
        assertThat(inspections()).singleElement().satisfies(e -> assertThat(e.details())
                .containsEntry("failure", "refused"));
        assertThat(settings.node(CertsInfo.ID).get("address", "")).isEqualTo(address);
    }

    @Test
    void refusesWhatIsntAServerWithoutConnecting() throws Exception {
        CertsView view = view();
        onFx(() -> {
            view.addressField().setText("-connect");
            view.inspect();
            return null;
        });
        assertThat(view.isRunning()).isFalse();
        assertThat(inspections()).isEmpty();
    }
}
