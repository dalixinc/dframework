package com.dframework.certs;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;

/**
 * DFramework Web reads certificates in the browser with its own small reader ({@code web/src/cartridges/certs}).
 * This checks that the values its tests expect, in {@code samples/expected.json}, are what this Cartridge's own
 * {@link CertInfo} says for the same files, so the browser and the desktop describe a certificate alike.
 *
 * <p>To write the file again after adding a sample, run this test with {@code DFRAMEWORK_WRITE_WEB_SAMPLES=true}
 * in the environment.
 */
class WebSamplesTest {

    private static final Path SAMPLES = Path.of("..", "web", "src", "cartridges", "certs", "samples");

    @Test
    void theWebReadersExpectedValuesAreJavas() throws IOException, CertificateException, JsonException {
        Map<String, Object> made = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(SAMPLES)) {
            for (Path file : files.filter(f -> f.toString().matches(".*\\.(pem|der|crt|cer)$")).sorted().toList()) {
                List<Map<String, Object>> certs = new ArrayList<>();
                try (InputStream in = Files.newInputStream(file)) {
                    for (var c : CertificateFactory.getInstance("X.509").generateCertificates(in)) {
                        certs.add(describe(CertInfo.of((X509Certificate) c)));
                    }
                }
                made.put(file.getFileName().toString(), certs);
            }
        }
        String json = Json.write(made) + "\n";
        Path expected = SAMPLES.resolve("expected.json");
        if ("true".equals(System.getenv("DFRAMEWORK_WRITE_WEB_SAMPLES"))) {
            Files.writeString(expected, json, StandardCharsets.UTF_8);
        }
        assertThat(made).as("samples").isNotEmpty();
        assertThat(Json.parse(Files.readString(expected))).isEqualTo(Json.parse(json));
    }

    private static Map<String, Object> describe(CertInfo c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("subject", c.subject());
        m.put("subjectName", c.subjectName());
        m.put("issuer", c.issuer());
        m.put("issuerName", c.issuerName());
        m.put("notBefore", c.notBefore().toString());
        m.put("notAfter", c.notAfter().toString());
        m.put("serial", c.serial());
        m.put("signature", c.signature());
        m.put("key", c.key());
        m.put("names", c.names());
        m.put("sha256", c.sha256());
        m.put("authority", c.authority());
        m.put("selfSigned", c.selfSigned());
        m.put("pem", c.pem());
        return m;
    }
}
