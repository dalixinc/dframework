package com.dframework.certs;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

import javax.security.auth.x500.X500Principal;

/**
 * One certificate, described in plain values a view can show and an audit
 * record can carry.
 *
 * @param subject       who it's for, as a distinguished name
 * @param subjectName   the short form: its common name, or the first part of the name
 * @param issuer        who signed it, as a distinguished name
 * @param issuerName    the short form of the issuer
 * @param notBefore     when it starts to be valid
 * @param notAfter      when it expires
 * @param serial        its serial number, in hex
 * @param signature     the algorithm it was signed with, such as {@code SHA256withRSA}
 * @param key           its public key in words, such as {@code RSA 2048} or {@code EC 256}
 * @param names         the names it's valid for (its subject alternative names)
 * @param sha256        its SHA-256 fingerprint, as colon-separated hex
 * @param authority     whether it may sign other certificates (a CA)
 * @param selfSigned    whether it signed itself (a root, or a home-made certificate)
 * @param pem           the certificate in PEM form, for copying
 */
public record CertInfo(String subject, String subjectName, String issuer, String issuerName, Instant notBefore,
        Instant notAfter, String serial, String signature, String key, List<String> names, String sha256,
        boolean authority, boolean selfSigned, String pem) {

    public CertInfo {
        names = List.copyOf(names);
    }

    /** Describes a certificate. */
    public static CertInfo of(X509Certificate c) {
        String subject = c.getSubjectX500Principal().getName(X500Principal.RFC2253);
        String issuer = c.getIssuerX500Principal().getName(X500Principal.RFC2253);
        byte[] der;
        try {
            der = c.getEncoded();
        } catch (CertificateEncodingException e) {
            throw new IllegalArgumentException("Can't encode the certificate", e);
        }
        return new CertInfo(subject, shortName(subject), issuer, shortName(issuer), c.getNotBefore().toInstant(),
                c.getNotAfter().toInstant(), c.getSerialNumber().toString(16).toUpperCase(Locale.ROOT),
                c.getSigAlgName(), key(c.getPublicKey()), names(c), fingerprint(der), c.getBasicConstraints() >= 0,
                c.getSubjectX500Principal().equals(c.getIssuerX500Principal()), pem(der));
    }

    /** Whether {@code now} is past its expiry. */
    public boolean isExpired(Instant now) {
        return now.isAfter(notAfter);
    }

    /** Whether {@code now} is before it starts. */
    public boolean isNotYetValid(Instant now) {
        return now.isBefore(notBefore);
    }

    /** The common name ({@code CN=}) of a distinguished name, or its first part. */
    static String shortName(String dn) {
        List<String> parts = rdns(dn);
        for (String part : parts) {
            if (part.regionMatches(true, 0, "CN=", 0, 3)) {
                return part.substring(3);
            }
        }
        for (String part : parts) {
            if (part.regionMatches(true, 0, "O=", 0, 2)) {
                return part.substring(2);
            }
        }
        return parts.isEmpty() ? dn : parts.get(0).replaceFirst("^[A-Za-z0-9.]+=", "");
    }

    /** Splits an RFC 2253 name at its unescaped commas, and unescapes each part. */
    private static List<String> rdns(String dn) {
        List<String> parts = new ArrayList<>();
        StringBuilder part = new StringBuilder();
        for (int i = 0; i < dn.length(); i++) {
            char ch = dn.charAt(i);
            if (ch == '\\' && i + 1 < dn.length()) {
                part.append(dn.charAt(++i));
            } else if (ch == ',') {
                parts.add(part.toString().strip());
                part.setLength(0);
            } else {
                part.append(ch);
            }
        }
        if (!part.isEmpty()) {
            parts.add(part.toString().strip());
        }
        return parts;
    }

    private static String key(PublicKey key) {
        if (key instanceof RSAPublicKey rsa) {
            return "RSA " + rsa.getModulus().bitLength();
        }
        if (key instanceof ECPublicKey ec) {
            return "EC " + ec.getParams().getCurve().getField().getFieldSize();
        }
        return key.getAlgorithm();
    }

    /** DNS names and IP addresses from the subject alternative names. */
    private static List<String> names(X509Certificate c) {
        List<String> names = new ArrayList<>();
        try {
            Collection<List<?>> alternatives = c.getSubjectAlternativeNames();
            if (alternatives != null) {
                for (List<?> entry : alternatives) {
                    Object type = entry.get(0);
                    if ((Integer.valueOf(2).equals(type) || Integer.valueOf(7).equals(type))
                            && entry.get(1) instanceof String name) {
                        names.add(name);
                    }
                }
            }
        } catch (CertificateParsingException e) {
            // no readable names: the list stays empty
        }
        return names;
    }

    private static String fingerprint(byte[] der) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(der);
            return HexFormat.ofDelimiter(":").withUpperCase().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every JDK has SHA-256", e);
        }
    }

    private static String pem(byte[] der) {
        return "-----BEGIN CERTIFICATE-----\n" + Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(der)
                + "\n-----END CERTIFICATE-----\n";
    }
}
