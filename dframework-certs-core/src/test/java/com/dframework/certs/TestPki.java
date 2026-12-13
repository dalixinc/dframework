package com.dframework.certs;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;

/**
 * A small certificate authority made with the JDK's {@code keytool}: a root,
 * an intermediate it signed, and server certificates the intermediate signed
 * for {@code localhost}. Each can be served over TLS on a local port.
 */
final class TestPki {

    static final char[] PASSWORD = "changeit".toCharArray();

    final X509Certificate root;
    final X509Certificate intermediate;
    final X509Certificate server;
    final X509Certificate expired;
    final X509Certificate wrongName;
    final X509Certificate selfSigned;
    final PrivateKey serverKey;
    final PrivateKey selfSignedKey;

    TestPki(Path dir) throws Exception {
        Path ca = dir.resolve("ca.p12");
        Path keys = dir.resolve("server.p12");
        keytool(dir, "-genkeypair", "-alias", "root", "-keyalg", "EC", "-groupname", "secp256r1",
                "-dname", "CN=Test Root CA,O=DFramework Tests", "-ext", "bc:c", "-validity", "3650",
                "-keystore", ca.toString());
        keytool(dir, "-genkeypair", "-alias", "inter", "-keyalg", "EC", "-groupname", "secp256r1",
                "-dname", "CN=Test Intermediate CA,O=DFramework Tests", "-keystore", ca.toString());
        keytool(dir, "-certreq", "-alias", "inter", "-keystore", ca.toString(), "-file", "inter.csr");
        keytool(dir, "-gencert", "-alias", "root", "-keystore", ca.toString(), "-infile", "inter.csr",
                "-outfile", "inter.pem", "-ext", "bc:c=ca:true,pathlen:0", "-validity", "1825", "-rfc");
        keytool(dir, "-exportcert", "-alias", "root", "-keystore", ca.toString(), "-file", "root.pem", "-rfc");
        keytool(dir, "-importcert", "-alias", "inter", "-keystore", ca.toString(), "-file", "inter.pem", "-noprompt");

        keytool(dir, "-genkeypair", "-alias", "server", "-keyalg", "EC", "-groupname", "secp256r1",
                "-dname", "CN=localhost,O=DFramework Tests", "-keystore", keys.toString());
        keytool(dir, "-certreq", "-alias", "server", "-keystore", keys.toString(), "-file", "server.csr");
        keytool(dir, "-gencert", "-alias", "inter", "-keystore", ca.toString(), "-infile", "server.csr",
                "-outfile", "server.pem", "-ext", "san=dns:localhost,ip:127.0.0.1", "-validity", "90", "-rfc");
        keytool(dir, "-gencert", "-alias", "inter", "-keystore", ca.toString(), "-infile", "server.csr",
                "-outfile", "expired.pem", "-ext", "san=dns:localhost,ip:127.0.0.1", "-startdate", "-400d",
                "-validity", "30", "-rfc");
        keytool(dir, "-gencert", "-alias", "inter", "-keystore", ca.toString(), "-infile", "server.csr",
                "-outfile", "wrong.pem", "-ext", "san=dns:other.example,dns:www.other.example", "-validity", "90",
                "-rfc");
        keytool(dir, "-genkeypair", "-alias", "self", "-keyalg", "EC", "-groupname", "secp256r1",
                "-dname", "CN=localhost", "-ext", "san=dns:localhost,ip:127.0.0.1", "-validity", "90",
                "-keystore", keys.toString());

        root = read(dir.resolve("root.pem"));
        intermediate = read(dir.resolve("inter.pem"));
        server = read(dir.resolve("server.pem"));
        expired = read(dir.resolve("expired.pem"));
        wrongName = read(dir.resolve("wrong.pem"));
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(keys)) {
            store.load(in, PASSWORD);
        }
        serverKey = (PrivateKey) store.getKey("server", PASSWORD);
        selfSignedKey = (PrivateKey) store.getKey("self", PASSWORD);
        selfSigned = (X509Certificate) store.getCertificate("self");
    }

    /** A trust store holding only the test root. */
    KeyStore trustingRoot() throws Exception {
        KeyStore trust = KeyStore.getInstance("PKCS12");
        trust.load(null, null);
        trust.setCertificateEntry("root", root);
        return trust;
    }

    /** Serves {@code chain} with {@code key} on a free local port until closed. */
    Server serve(PrivateKey key, X509Certificate... chain) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        store.load(null, null);
        store.setKeyEntry("k", key, PASSWORD, chain.clone());
        KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keyManagers.init(store, PASSWORD);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keyManagers.getKeyManagers(), null, null);
        SSLServerSocket socket = (SSLServerSocket) context.getServerSocketFactory()
                .createServerSocket(0, 10, InetAddress.getLoopbackAddress());
        return new Server(socket);
    }

    /** A TLS server answering handshakes, then hanging up. */
    static final class Server implements AutoCloseable {
        final SSLServerSocket socket;

        Server(SSLServerSocket socket) {
            this.socket = socket;
            Thread thread = new Thread(() -> {
                while (!socket.isClosed()) {
                    try (SSLSocket client = (SSLSocket) socket.accept()) {
                        client.setSoTimeout(5_000);
                        client.startHandshake();
                    } catch (IOException e) {
                        // the inspector hangs up straight after the handshake; that's expected
                    }
                }
            }, "test-tls-server");
            thread.setDaemon(true);
            thread.start();
        }

        int port() {
            return socket.getLocalPort();
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    private static X509Certificate read(Path pem) throws Exception {
        try (InputStream in = Files.newInputStream(pem)) {
            return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
        }
    }

    private static void keytool(Path dir, String... args) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "keytool").toString());
        command.addAll(List.of(args));
        command.addAll(List.of("-storepass", "changeit", "-keypass", "changeit", "-storetype", "PKCS12"));
        Process p = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        p.getOutputStream().close();
        String output = new String(p.getInputStream().readAllBytes());
        if (!p.waitFor(60, TimeUnit.SECONDS) || p.exitValue() != 0) {
            throw new IllegalStateException("keytool " + String.join(" ", args) + " failed:\n" + output);
        }
    }
}
