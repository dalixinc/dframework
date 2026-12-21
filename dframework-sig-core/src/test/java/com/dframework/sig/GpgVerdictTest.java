package com.dframework.sig;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Reads gpg's output, saved from gpg 2.4 for each outcome, so these run with or without gpg. */
class GpgVerdictTest {

    static List<String> sample(String name) throws IOException {
        try (InputStream in = GpgVerdictTest.class.getResourceAsStream("gpg/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }

    @Test
    void aGoodSignatureByATrustedKey() throws Exception {
        GpgVerdict v = GpgVerdict.read(sample("good-trusted.txt"));

        assertThat(v.outcome()).isEqualTo(GpgVerdict.Outcome.TRUSTED);
        assertThat(v.signer()).isEqualTo("Test Publisher <publisher@example.test>");
        assertThat(v.keyId()).isEqualTo("B657AB921BB7E91C");
        assertThat(v.fingerprint()).isEqualTo("1F0F52EF1B1C9C0101619C86B657AB921BB7E91C");
        assertThat(v.signed()).contains(Instant.ofEpochSecond(1797869037));
        assertThat(v.trust()).isEqualTo("TRUST_ULTIMATE");
    }

    @Test
    void aGoodSignatureByAKeyNotMarkedTrusted() throws Exception {
        GpgVerdict v = GpgVerdict.read(sample("good-untrusted.txt"));

        assertThat(v.outcome()).isEqualTo(GpgVerdict.Outcome.NOT_TRUSTED);
        assertThat(v.trust()).isEqualTo("TRUST_UNDEFINED");
        SignatureCheck.Result own = new SignatureCheck.Result(v, false, List.of(), List.of(), 0, Optional.empty());
        SignatureCheck.Result chosen = new SignatureCheck.Result(v, true, List.of(), List.of(), 0, Optional.empty());
        assertThat(GpgReport.status(own).text()).contains("isn't marked as trusted on this keyring. Check the fingerprint");
        assertThat(GpgReport.status(chosen).text()).contains("matches the chosen key file", "temporary keyring",
                "Check the key's fingerprint with the publisher");
    }

    @Test
    void aBadSignature() throws Exception {
        GpgVerdict v = GpgVerdict.read(sample("bad.txt"));

        assertThat(v.outcome()).isEqualTo(GpgVerdict.Outcome.BAD);
        assertThat(GpgReport.status(result(v)).text()).startsWith("The signature doesn't match this file.");
    }

    @Test
    void aSignatureByAKeyThatIsntThere() throws Exception {
        GpgVerdict v = GpgVerdict.read(sample("no-key.txt"));

        assertThat(v.outcome()).isEqualTo(GpgVerdict.Outcome.NO_KEY);
        assertThat(v.keyId()).isEqualTo("B657AB921BB7E91C");
        assertThat(v.fingerprint()).isEqualTo("1F0F52EF1B1C9C0101619C86B657AB921BB7E91C");
        assertThat(GpgReport.status(result(v)).text()).contains("choose the publisher's public key file",
                "gpg --import <key file>");
    }

    @Test
    void anExpiredOrRevokedKey() throws Exception {
        GpgVerdict expired = GpgVerdict.read(sample("expired-key.txt"));
        GpgVerdict revoked = GpgVerdict.read(sample("revoked.txt"));

        assertThat(expired.outcome()).isEqualTo(GpgVerdict.Outcome.EXPIRED_OR_REVOKED);
        assertThat(expired.why()).isEqualTo("The key that made it has expired.");
        assertThat(expired.signed()).contains(Instant.parse("2020-01-01T01:00:00Z"));
        assertThat(revoked.outcome()).isEqualTo(GpgVerdict.Outcome.EXPIRED_OR_REVOKED);
        assertThat(revoked.why()).isEqualTo("The key that made it has been revoked by its owner.");
        assertThat(GpgReport.status(result(revoked)).text())
                .isEqualTo("The signature matches by Gone Publisher <gone@example.test>, but the key that made it has "
                        + "been revoked by its owner. Ask the publisher for a current signature or key.");
    }

    @Test
    void notASignatureAtAll() throws Exception {
        GpgVerdict v = GpgVerdict.read(sample("not-a-signature.txt"));

        assertThat(v.outcome()).isEqualTo(GpgVerdict.Outcome.COULDNT_CHECK);
        assertThat(v.why()).isEqualTo("gpg found no signature in the signature file.");
        assertThat(GpgVerdict.read(sample("clearsigned.txt")).outcome()).isEqualTo(GpgVerdict.Outcome.COULDNT_CHECK);
        assertThat(GpgVerdict.read(List.of()).outcome()).isEqualTo(GpgVerdict.Outcome.COULDNT_CHECK);
    }

    @Test
    void readsBothWaysGpgWritesATime() {
        assertThat(GpgVerdict.time("1797869037")).contains(Instant.ofEpochSecond(1797869037));
        assertThat(GpgVerdict.time("20201231T120000")).contains(Instant.parse("2020-12-31T12:00:00Z"));
        assertThat(GpgVerdict.time("0")).isEmpty();
        assertThat(GpgVerdict.time("-")).isEmpty();
        assertThat(GpgVerdict.grouped("1F0F52EF1B1C9C0101619C86B657AB921BB7E91C"))
                .isEqualTo("1F0F 52EF 1B1C 9C01 0161  9C86 B657 AB92 1BB7 E91C");
    }

    private static SignatureCheck.Result result(GpgVerdict v) {
        return new SignatureCheck.Result(v, false, List.of(), List.of(), 0, Optional.empty());
    }
}
