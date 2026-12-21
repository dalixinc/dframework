package com.dframework.webapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgCommands;
import com.dframework.sig.HostSystem;
import com.dframework.sig.SigSetup;
import com.dframework.sig.SignatureCheck;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;

/**
 * Certificate Inspector's and Signature Manager's Local mode, called as {@link WebApi} calls them: what each
 * accepts and refuses, and a real run of each, against a TLS server on this computer and a throwaway keyring.
 */
class LocalCartridgesTest {

    @TempDir
    Path temp;

    private final AuditLog audit = AuditLog.inMemory();

    @Test
    void certsTakesOnlyAnAddressTheDesktopWouldTake() {
        CertsEndpoint certs = new CertsEndpoint(audit);
        assertThat(certs.inspect("").status()).isEqualTo(400);
        assertThat(certs.inspect("address=-connect").status()).isEqualTo(400);
        assertThat(certs.inspect("address=a%20b.com").status()).isEqualTo(400);
        assertThat(certs.inspect("address=example.com&program=openssl").body()).containsEntry("error", "Unknown parameter: program");
        assertThat(certs.inspect("address=a.com&address=b.com").body()).containsEntry("error", "Given twice: address");
        assertThat(CertsEndpoint.target("address=https%3A%2F%2Fexample.com%3A8443%2Fpage")).hasValueSatisfying(t ->
                assertThat(t.display()).isEqualTo("example.com:8443"));
        assertThat(audit.recent()).as("refusals aren't recorded").isEmpty();
    }

    @Test
    void certsSaysWhenNothingAnswers() throws Exception {
        int port;
        try (java.net.ServerSocket free = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = free.getLocalPort();
        }
        CertsEndpoint.Answer answer = new CertsEndpoint(audit).inspect("address=127.0.0.1:" + port);
        assertThat(answer.status()).isEqualTo(200);
        assertThat(answer.body()).containsEntry("ok", true).containsEntry("connected", false)
                .containsEntry("statusTone", "bad");
        assertThat((String) answer.body().get("statusText")).contains("accepted the connection");
        assertThat(audit.recent()).singleElement().satisfies(e -> assertThat(e.details()).containsEntry("via", "DFramework Web"));
    }

    /** A real TLS server on 127.0.0.1, with a self-signed certificate keytool makes for the test. */
    @Test
    void certsReadsARealServersChain() throws Exception {
        Path keystore = temp.resolve("server.p12");
        Path keytool = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win") ? "keytool.exe" : "keytool");
        CommandRunner.Outcome made = new CommandRunner().run(List.of(keytool.toString(), "-genkeypair", "-alias", "test",
                "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=Test Server, O=DFramework Tests", "-validity", "30",
                "-ext", "SAN=ip:127.0.0.1", "-keystore", keystore.toString(), "-storetype", "PKCS12",
                "-storepass", "changeit", "-keypass", "changeit"), line -> { });
        assertThat(made.exitCode()).as(String.join("\n", made.lines())).isZero();

        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(keystore)) {
            store.load(in, "changeit".toCharArray());
        }
        KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, "changeit".toCharArray());
        SSLContext tls = SSLContext.getInstance("TLS");
        tls.init(keys.getKeyManagers(), null, null);
        HttpsServer server = HttpsServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(tls));
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        try {
            CertsEndpoint.Answer answer = new CertsEndpoint(audit).inspect("address=127.0.0.1:" + server.getAddress().getPort());

            assertThat(answer.body()).containsEntry("ok", true).containsEntry("connected", true).containsEntry("trusted", false);
            assertThat((String) answer.body().get("statusText")).contains("isn't trusted", "self-signed");
            assertThat((String) answer.body().get("command")).startsWith("openssl s_client -connect 127.0.0.1:");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> chain = (List<Map<String, Object>>) answer.body().get("chain");
            assertThat(chain).singleElement().satisfies(c -> {
                assertThat(c).containsEntry("role", "Server").containsEntry("subjectName", "Test Server")
                        .containsEntry("selfSigned", true).containsEntry("names", List.of("127.0.0.1"));
                assertThat((String) c.get("key")).isEqualTo("EC 256");
                assertThat((String) c.get("pem")).startsWith("-----BEGIN CERTIFICATE-----");
                assertThat((String) c.get("sha256")).matches("([0-9A-F]{2}:){31}[0-9A-F]{2}");
            });
            assertThat(audit.recent()).singleElement().satisfies(e -> assertThat(e.details())
                    .containsEntry("via", "DFramework Web").containsEntry("trusted", "false"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void keysNeverMakesAKeyringAndRefusesAnythingButAFingerprint() {
        Path none = temp.resolve("no-keyring");
        SigEndpoint sig = new SigEndpoint(audit, setup(none));
        Optional<Gpg> gpg = setup(none).findGpg();
        assumeTrue(gpg.isPresent(), "gpg isn't installed here");

        SigEndpoint.Answer listed = sig.keys("");
        assertThat(listed.body()).containsEntry("ok", false);
        assertThat((String) listed.body().get("problem")).isNotEmpty();
        assertThat(none).as("asking never makes a keyring").doesNotExist();
        assertThat(sig.keys("program=gpg").status()).isEqualTo(400);
        assertThat(sig.key("fingerprint=--export-secret-keys").status()).isEqualTo(400);
        assertThat(sig.key("fingerprint=ABC").status()).isEqualTo(400);
        assertThat(sig.key("fingerprint=" + "A".repeat(40) + "&x=1").status()).isEqualTo(400);
    }

    /** A key pair made in a throwaway keyring: listed as a public and a private key, and only the public one shown. */
    @Test
    void listsARealKeyringAndShowsOnlyPublicKeys() throws Exception {
        Path keyring = SignatureCheck.temporaryHome();
        SigSetup setup = setup(keyring);
        Optional<Gpg> gpg = setup.findGpg();
        assumeTrue(gpg.isPresent(), "gpg isn't installed here");
        try {
            CommandRunner.Outcome made = new CommandRunner().run(List.of(gpg.get().program().toString(), "--batch",
                    "--no-tty", "--homedir", keyring.toString(), "--pinentry-mode", "loopback", "--passphrase", "",
                    "--quick-gen-key", "Web Tester <web@example.test>", "ed25519", "sign", "0"), line -> { });
            assertThat(made.exitCode()).isZero();
            SigEndpoint sig = new SigEndpoint(audit, setup);

            SigEndpoint.Answer listed = sig.keys("");
            assertThat(listed.body()).containsEntry("ok", true);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> keys = (List<Map<String, Object>>) listed.body().get("keys");
            assertThat(keys).extracting(k -> k.get("kind")).containsExactly("public", "private");
            assertThat(keys).allSatisfy(k -> assertThat(k).containsEntry("owner", "Web Tester <web@example.test>"));
            String fingerprint = (String) keys.get(0).get("fingerprint");

            SigEndpoint.Answer shown = sig.key("fingerprint=" + fingerprint);
            assertThat(shown.body()).containsEntry("ok", true);
            assertThat((String) shown.body().get("armour")).startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----")
                    .doesNotContain("PRIVATE");
            assertThat(audit.recent()).isNotEmpty().allSatisfy(e -> assertThat(e.details()).containsEntry("via", "DFramework Web"));
        } finally {
            Optional<Path> gpgconf = gpg.flatMap(GpgCommands::gpgconf);
            if (gpgconf.isPresent()) {
                new CommandRunner().run(GpgCommands.stopAgents(gpgconf.get(), keyring), l -> { });
                new CommandRunner().run(GpgCommands.removeSocketFolder(gpgconf.get(), keyring), l -> { });
            }
            SignatureCheck.deleteAll(keyring);
        }
    }

    private static SigSetup setup(Path keyring) {
        return new SigSetup(Map.of("GNUPGHOME", keyring.toString(), "PATH", System.getenv().getOrDefault("PATH", "")),
                HostSystem.current());
    }
}
