package com.dframework.certs;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.NoRouteToHostException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;

/**
 * The Certificate Inspector's engine: connects to a server over TLS, the way
 * Java's own HTTPS client would, and reports the certificate chain the
 * server sends and whether Java trusts it.
 *
 * <p>The connection always completes, trusted or not, so an expired or
 * home-made certificate can still be looked at: a recording trust manager
 * keeps the chain and the verdict of Java's real one instead of refusing.
 * Nothing is sent after the handshake; the connection is closed at once.
 *
 * <p>{@link #inspect} blocks: call it off the user-interface thread.
 * {@link #cancel} from any thread closes the connection.
 */
public final class CertInspector {

    /** How long a connection and handshake get by default. */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    /** What was wrong with the chain, when Java wouldn't trust it. */
    public enum Problem {
        /** A certificate in the chain has expired. */
        EXPIRED,
        /** A certificate in the chain isn't valid yet. */
        NOT_YET_VALID,
        /** The certificate is trusted, but isn't for the name asked for. */
        WRONG_NAME,
        /** Not signed by an authority in the trust store: self-signed, or a missing intermediate. */
        UNTRUSTED,
        /** Something else; the detail says what. */
        OTHER
    }

    /** Why there's no chain at all. */
    public enum Failure {
        UNKNOWN_HOST, REFUSED, TIMEOUT, NOT_TLS, HANDSHAKE, CANCELLED, OTHER
    }

    /**
     * What one inspection found.
     *
     * @param chain      the certificates the server sent, its own first
     * @param anchor     the trusted root the chain leads to, from the trust store, when it wasn't sent
     * @param protocol   the TLS version agreed, such as {@code TLSv1.3}; empty if it failed
     * @param cipher     the cipher suite agreed
     * @param problem    why the chain isn't trusted; empty when it is
     * @param failure    why there's no chain; empty when the handshake completed
     * @param detail     the system's own words for the problem or failure, or {@code ""}
     * @param at         when it was done, for expiry sums
     * @param durationMs how long it took
     */
    public record Inspection(CertTarget target, List<CertInfo> chain, Optional<CertInfo> anchor, String protocol,
            String cipher, Optional<Problem> problem, Optional<Failure> failure, String detail, Instant at,
            long durationMs) {

        public Inspection {
            chain = List.copyOf(chain);
        }

        /** Whether the server answered with a chain Java trusts for this name. */
        public boolean trusted() {
            return failure.isEmpty() && problem.isEmpty();
        }

        /** Whether a chain came back, trusted or not. */
        public boolean connected() {
            return failure.isEmpty();
        }

        /** The chain with the trusted root added when the server didn't send it: the whole path to the root. */
        public List<CertInfo> path() {
            return anchor.map(a -> java.util.stream.Stream.concat(chain.stream(), java.util.stream.Stream.of(a))
                    .toList()).orElse(chain);
        }
    }

    private final KeyStore trustStore;
    private final Duration timeout;
    private final Clock clock;
    private volatile Socket current;
    private volatile boolean cancelled;

    /** An inspector trusting what Java trusts, with the default timeout. */
    public CertInspector() {
        this(null, DEFAULT_TIMEOUT, Clock.systemUTC());
    }

    /**
     * @param trustStore the authorities to trust, or {@code null} for Java's own (its {@code cacerts})
     */
    public CertInspector(KeyStore trustStore, Duration timeout, Clock clock) {
        this.trustStore = trustStore;
        this.timeout = timeout;
        this.clock = clock;
    }

    /** Connects to {@code target}, reads its chain and closes the connection. */
    public Inspection inspect(CertTarget target) {
        cancelled = false;
        long start = System.nanoTime();
        Instant at = clock.instant();
        Recorder recorder;
        SSLContext context;
        try {
            recorder = new Recorder(javaTrustManager());
            context = SSLContext.getInstance("TLS");
            context.init(null, new TrustManager[] {recorder}, null);
        } catch (GeneralSecurityException e) {
            return failed(target, Failure.OTHER, e, at, start);
        }
        int millis = (int) Math.min(Integer.MAX_VALUE, timeout.toMillis());
        try (Socket plain = new Socket()) {
            current = plain;
            plain.connect(new InetSocketAddress(target.host(), target.port()), millis);
            plain.setSoTimeout(millis);
            try (SSLSocket tls = (SSLSocket) context.getSocketFactory()
                    .createSocket(plain, target.host(), target.port(), true)) {
                SSLParameters parameters = tls.getSSLParameters();
                parameters.setEndpointIdentificationAlgorithm("HTTPS");   // check the name, as a browser would
                tls.setSSLParameters(parameters);
                tls.startHandshake();
                SSLSession session = tls.getSession();
                List<CertInfo> chain = recorder.chain == null ? List.of()
                        : Arrays.stream(recorder.chain).map(CertInfo::of).toList();
                Optional<Problem> problem = recorder.problem == null ? Optional.empty()
                        : Optional.of(problem(recorder.problem, recorder.chain, at));
                return new Inspection(target, chain, anchor(recorder), session.getProtocol(),
                        session.getCipherSuite(), problem, Optional.empty(),
                        recorder.problem == null ? "" : message(recorder.problem), at, elapsed(start));
            }
        } catch (IOException | RuntimeException e) {
            return failed(target, cancelled ? Failure.CANCELLED : failure(e), e, at, start);
        } finally {
            current = null;
        }
    }

    /** Stops an inspection that's running, if there is one. */
    public void cancel() {
        cancelled = true;
        Socket s = current;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
                // closing is all we wanted
            }
        }
    }

    private X509ExtendedTrustManager javaTrustManager() throws GeneralSecurityException {
        TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(trustStore);
        for (TrustManager manager : factory.getTrustManagers()) {
            if (manager instanceof X509ExtendedTrustManager extended) {
                return extended;
            }
        }
        throw new GeneralSecurityException("No X.509 trust manager");
    }

    /**
     * The trusted root the chain leads to, if the server didn't send it: the
     * authority whose name is the last certificate's issuer and whose key
     * verifies its signature.
     */
    private static Optional<CertInfo> anchor(Recorder recorder) {
        if (recorder.chain == null || recorder.chain.length == 0) {
            return Optional.empty();
        }
        X509Certificate last = recorder.chain[recorder.chain.length - 1];
        if (last.getSubjectX500Principal().equals(last.getIssuerX500Principal())) {
            return Optional.empty();   // the server sent its root
        }
        for (X509Certificate authority : recorder.delegate.getAcceptedIssuers()) {
            if (authority.getSubjectX500Principal().equals(last.getIssuerX500Principal())) {
                try {
                    last.verify(authority.getPublicKey());
                    return Optional.of(CertInfo.of(authority));
                } catch (GeneralSecurityException notThisOne) {
                    // same name, different key: keep looking
                }
            }
        }
        return Optional.empty();
    }

    static Problem problem(CertificateException e, X509Certificate[] chain, Instant at) {
        if (chain != null) {
            for (X509Certificate c : chain) {
                if (at.isAfter(c.getNotAfter().toInstant())) {
                    return Problem.EXPIRED;
                }
                if (at.isBefore(c.getNotBefore().toInstant())) {
                    return Problem.NOT_YET_VALID;
                }
            }
        }
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof CertificateExpiredException) {
                return Problem.EXPIRED;
            }
            if (t instanceof CertificateNotYetValidException) {
                return Problem.NOT_YET_VALID;
            }
        }
        String text = message(e).toLowerCase(Locale.ROOT);
        if (text.contains("no subject alternative") || text.contains("no name matching")) {
            return Problem.WRONG_NAME;
        }
        if (text.contains("pkix path building failed") || text.contains("unable to find valid certification path")
                || text.contains("path does not chain") || text.contains("untrusted")) {
            return Problem.UNTRUSTED;
        }
        return Problem.OTHER;
    }

    static Failure failure(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof UnknownHostException) {
                return Failure.UNKNOWN_HOST;
            }
            if (t instanceof ConnectException || t instanceof NoRouteToHostException) {
                return Failure.REFUSED;
            }
            if (t instanceof SocketTimeoutException) {
                return Failure.TIMEOUT;
            }
        }
        String text = message(e).toLowerCase(Locale.ROOT);
        if (text.contains("unsupported or unrecognized ssl message") || text.contains("plaintext")) {
            return Failure.NOT_TLS;
        }
        return e instanceof SSLException ? Failure.HANDSHAKE : Failure.OTHER;
    }

    private Inspection failed(CertTarget target, Failure failure, Throwable e, Instant at, long start) {
        return new Inspection(target, List.of(), Optional.empty(), "", "", Optional.empty(), Optional.of(failure),
                message(e), at, elapsed(start));
    }

    /** The innermost message, which is usually the one that says what happened. */
    static String message(Throwable e) {
        String text = e.toString();
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t.getMessage() != null && !t.getMessage().isBlank()) {
                text = t.getMessage();
            }
        }
        return text;
    }

    private static long elapsed(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }

    /**
     * Keeps the chain and Java's verdict on it, and lets the handshake go on
     * either way: the connection only reads certificates and is closed at once.
     */
    private static final class Recorder extends X509ExtendedTrustManager {

        final X509ExtendedTrustManager delegate;
        X509Certificate[] chain;
        CertificateException problem;

        Recorder(X509ExtendedTrustManager delegate) {
            this.delegate = delegate;
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) {
            this.chain = chain.clone();
            try {
                delegate.checkServerTrusted(chain, authType, socket);
            } catch (CertificateException e) {
                problem = e;
            }
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {
            this.chain = chain.clone();
            try {
                delegate.checkServerTrusted(chain, authType, engine);
            } catch (CertificateException e) {
                problem = e;
            }
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) {
            this.chain = chain.clone();
            try {
                delegate.checkServerTrusted(chain, authType);
            } catch (CertificateException e) {
                problem = e;
            }
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket)
                throws CertificateException {
            throw new CertificateException("The inspector never acts as a server");
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine)
                throws CertificateException {
            throw new CertificateException("The inspector never acts as a server");
        }

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            throw new CertificateException("The inspector never acts as a server");
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return delegate.getAcceptedIssuers();
        }
    }
}
