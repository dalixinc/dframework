package com.dframework.certs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CertInspectorTest {

    @TempDir
    static Path dir;

    static TestPki pki;

    @BeforeAll
    static void makeCertificates() throws Exception {
        pki = new TestPki(dir);
    }

    private static CertInspector trustingTestRoot() throws Exception {
        return new CertInspector(pki.trustingRoot(), Duration.ofSeconds(5), Clock.systemUTC());
    }

    private static CertTarget local(int port) {
        return new CertTarget("localhost", port);
    }

    @Test
    void readsATrustedChainAndFindsTheRootItLeadsTo() throws Exception {
        try (TestPki.Server server = pki.serve(pki.serverKey, pki.server, pki.intermediate)) {
            CertInspector.Inspection i = trustingTestRoot().inspect(local(server.port()));

            assertThat(i.trusted()).as(i.detail()).isTrue();
            assertThat(i.protocol()).startsWith("TLSv1.");
            assertThat(i.chain()).extracting(CertInfo::subjectName).containsExactly("localhost", "Test Intermediate CA");
            assertThat(i.anchor()).get().extracting(CertInfo::subjectName).isEqualTo("Test Root CA");
            assertThat(i.path()).hasSize(3);

            CertInfo leaf = i.chain().get(0);
            assertThat(leaf.issuerName()).isEqualTo("Test Intermediate CA");
            assertThat(leaf.names()).containsExactly("localhost", "127.0.0.1");
            assertThat(leaf.key()).isEqualTo("EC 256");
            assertThat(leaf.authority()).isFalse();
            assertThat(leaf.pem()).startsWith("-----BEGIN CERTIFICATE-----\n");
            assertThat(leaf.sha256()).matches("([0-9A-F]{2}:){31}[0-9A-F]{2}");
            assertThat(i.chain().get(1).authority()).isTrue();

            assertThat(CertsReport.role(i, i.path().get(0))).isEqualTo("Server");
            assertThat(CertsReport.role(i, i.path().get(1))).isEqualTo("Intermediate");
            assertThat(CertsReport.role(i, i.path().get(2))).isEqualTo("Root (trusted, not sent)");
            assertThat(CertsReport.daysLeft(leaf, i.at())).isBetween(88L, 90L);
            CertsReport.Status status = CertsReport.status(i, ZoneOffset.UTC);
            assertThat(status.tone()).isEqualTo(CertsReport.Tone.GOOD);
            assertThat(status.text()).startsWith("localhost:" + server.port() + " is trusted. Its certificate expires in 8");
        }
    }

    @Test
    void javasOwnTrustStoreDoesntKnowTheTestRoot() throws Exception {
        try (TestPki.Server server = pki.serve(pki.serverKey, pki.server, pki.intermediate)) {
            CertInspector.Inspection i = new CertInspector().inspect(local(server.port()));

            assertThat(i.connected()).isTrue();
            assertThat(i.problem()).contains(CertInspector.Problem.UNTRUSTED);
            assertThat(i.chain()).as("still read").hasSize(2);
            assertThat(i.anchor()).isEmpty();
            assertThat(CertsReport.problem(i)).contains("isn't signed by an authority Java trusts")
                    .contains("signed by Test Root CA");
        }
    }

    @Test
    void noticesAMissingIntermediate() throws Exception {
        try (TestPki.Server server = pki.serve(pki.serverKey, pki.server)) {
            CertInspector.Inspection i = trustingTestRoot().inspect(local(server.port()));
            assertThat(i.problem()).contains(CertInspector.Problem.UNTRUSTED);
            assertThat(CertsReport.problem(i)).contains("leaving out an intermediate");
        }
    }

    @Test
    void anExpiredCertificateIsReadAndSaidToBeExpired() throws Exception {
        try (TestPki.Server server = pki.serve(pki.serverKey, pki.expired, pki.intermediate)) {
            CertInspector.Inspection i = trustingTestRoot().inspect(local(server.port()));
            assertThat(i.problem()).contains(CertInspector.Problem.EXPIRED);
            assertThat(CertsReport.problem(i)).startsWith("localhost expired ").endsWith(" days ago.");
            assertThat(CertsReport.expiry(i.chain().get(0), i.at())).startsWith("Expired ");
            assertThat(CertsReport.expiryTone(i.chain().get(0), i.at())).isEqualTo(CertsReport.Tone.BAD);
        }
    }

    @Test
    void aCertificateForAnotherNameIsCaught() throws Exception {
        try (TestPki.Server server = pki.serve(pki.serverKey, pki.wrongName, pki.intermediate)) {
            CertInspector.Inspection i = trustingTestRoot().inspect(local(server.port()));
            assertThat(i.problem()).contains(CertInspector.Problem.WRONG_NAME);
            assertThat(CertsReport.problem(i))
                    .isEqualTo("the certificate isn't for localhost: it's for other.example, www.other.example.");
        }
    }

    @Test
    void aSelfSignedCertificateIsCalledThat() throws Exception {
        try (TestPki.Server server = pki.serve(pki.selfSignedKey, pki.selfSigned)) {
            CertInspector.Inspection i = trustingTestRoot().inspect(local(server.port()));
            assertThat(i.problem()).contains(CertInspector.Problem.UNTRUSTED);
            assertThat(i.chain()).singleElement().extracting(CertInfo::selfSigned).isEqualTo(true);
            assertThat(CertsReport.problem(i)).startsWith("the certificate is self-signed");
            assertThat(CertsReport.role(i, i.chain().get(0))).isEqualTo("Server");
        }
    }

    @Test
    void saysWhenNothingIsListening() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = probe.getLocalPort();
        }
        CertInspector.Inspection i = trustingTestRoot().inspect(local(port));
        assertThat(i.failure()).contains(CertInspector.Failure.REFUSED);
        assertThat(CertsReport.status(i, ZoneOffset.UTC).text()).startsWith("Nothing at localhost:" + port);
    }

    @Test
    void saysWhenTheServerDoesntSpeakTls() throws Exception {
        try (ServerSocket plain = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread answer = new Thread(() -> {
                try (Socket s = plain.accept(); OutputStream out = s.getOutputStream()) {
                    // Read first, as a real server does. Hanging up on unread data resets the connection,
                    // and then the client may never see the answer.
                    byte[] heard = new byte[16_384];
                    s.getInputStream().read(heard);
                    out.write("HTTP/1.0 400 Bad Request\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                    while (s.getInputStream().read(heard) >= 0) {
                        // until the client hangs up
                    }
                } catch (Exception ignored) {
                    // the test is over
                }
            });
            answer.setDaemon(true);
            answer.start();
            CertInspector.Inspection i = trustingTestRoot().inspect(local(plain.getLocalPort()));
            assertThat(i.failure()).contains(CertInspector.Failure.NOT_TLS);
            assertThat(CertsReport.failure(i)).contains("not with TLS");
        }
    }

    @Test
    void saysWhenTheNameDoesntResolve() throws Exception {
        CertInspector.Inspection i = trustingTestRoot().inspect(new CertTarget("no-such-host.invalid", 443));
        assertThat(i.failure()).contains(CertInspector.Failure.UNKNOWN_HOST);
        assertThat(CertsReport.details(i)).containsEntry("outcome", "failed").containsEntry("failure", "unknown_host");
    }
}
