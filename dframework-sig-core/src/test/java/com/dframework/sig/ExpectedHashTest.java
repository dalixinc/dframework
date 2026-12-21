package com.dframework.sig;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class ExpectedHashTest {

    private static final String SHA = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    private static ExpectedHash found(String text) {
        ExpectedHash.Reading r = ExpectedHash.read(text, Optional.of("ubuntu.iso"));
        assertThat(r).as(text).isInstanceOf(ExpectedHash.Found.class);
        return ((ExpectedHash.Found) r).hash();
    }

    private static String problem(String text) {
        ExpectedHash.Reading r = ExpectedHash.read(text, Optional.of("ubuntu.iso"));
        assertThat(r).as(text).isInstanceOf(ExpectedHash.Problem.class);
        return ((ExpectedHash.Problem) r).message();
    }

    @Test
    void readsTheHashAloneInEitherCase() {
        assertThat(found(SHA)).isEqualTo(new ExpectedHash(SHA, Optional.empty(), Optional.empty()));
        assertThat(found("  " + SHA.toUpperCase() + "\n").hex()).isEqualTo(SHA);
        assertThat(ExpectedHash.read("   ", Optional.empty())).isInstanceOf(ExpectedHash.Empty.class);
    }

    @Test
    void readsSumLinesWithTwoSpacesOrAStar() {
        assertThat(found(SHA + "  ubuntu.iso")).isEqualTo(new ExpectedHash(SHA, Optional.of("ubuntu.iso"), Optional.empty()));
        assertThat(found(SHA + " *ubuntu.iso").fileName()).contains("ubuntu.iso");
        assertThat(found(SHA + "  ./images/ubuntu.iso").fileName()).contains("ubuntu.iso");
        assertThat(found(SHA + "  my file (1).iso").fileName()).contains("my file (1).iso");
    }

    @Test
    void readsTheBsdStyleAndItsAlgorithm() {
        ExpectedHash h = found("SHA256 (ubuntu.iso) = " + SHA.toUpperCase());
        assertThat(h).isEqualTo(new ExpectedHash(SHA, Optional.of("ubuntu.iso"), Optional.of(HashAlgorithm.SHA_256)));
        assertThat(found("MD5 (old.zip) = d41d8cd98f00b204e9800998ecf8427e").algorithm()).contains(HashAlgorithm.MD5);
        assertThat(found("SHA3-256 (x) = " + SHA).algorithm()).contains(HashAlgorithm.SHA3_256);
    }

    @Test
    void readsHashesGroupedWithSpacesOrColons() {
        assertThat(found("E3:B0:C4:42:98:FC:1C:14:9A:FB:F4:C8:99:6F:B9:24:27:AE:41:E4:64:9B:93:4C:A4:95:99:1B:78:52:B8:55")
                .hex()).isEqualTo(SHA);
        assertThat(found("e3b0c442 98fc1c14 9afbf4c8 996fb924 27ae41e4 649b934c a495991b 7852b855").hex()).isEqualTo(SHA);
    }

    @Test
    void takesTheChosenFilesLineWhenSeveralArePasted() {
        String text = "# made by sha256sum\n" + "1".repeat(64) + "  other.iso\n" + SHA + " *ubuntu.iso\n";
        assertThat(found(text)).isEqualTo(new ExpectedHash(SHA, Optional.of("ubuntu.iso"), Optional.of(HashAlgorithm.SHA_256)));
        assertThat(ExpectedHash.read("1".repeat(64) + "  a.iso\n" + "2".repeat(64) + "  b.iso", Optional.of("c.iso")))
                .isEqualTo(new ExpectedHash.Problem("None of those lines is for c.iso. They're for: a.iso, b.iso."));
    }

    @Test
    void saysPlainlyWhenItIsntAHash() {
        assertThat(problem("hello there")).isEqualTo(ExpectedHash.NOT_A_HASH);
        assertThat(problem("not-hex-zz")).isEqualTo(ExpectedHash.NOT_A_HASH);
        assertThat(problem("abcdef0123")).startsWith("That's 10 hex digits, which isn't the length of any hash here.");
    }

    @Test
    void saysWhenTheLengthDoesntFitTheAlgorithm() {
        ExpectedHash md5 = found("d41d8cd98f00b204e9800998ecf8427e");
        assertThat(md5.problemWith(HashAlgorithm.MD5)).isEmpty();
        assertThat(md5.problemWith(HashAlgorithm.SHA_256)).contains(
                "That hash has 32 hex digits, but a SHA-256 hash has 64. It looks like MD5.");
        assertThat(found(SHA).problemWith(HashAlgorithm.SHA_512)).get().asString()
                .endsWith("It looks like SHA-256 or SHA-512/256 or SHA3-256.");
        assertThat(found("SHA512 (x) = " + "a".repeat(128)).problemWith(HashAlgorithm.SHA_256))
                .contains("The pasted line is a SHA-512 hash, not SHA-256. Choose SHA-512.");
        assertThat(found(SHA).problemWith(HashAlgorithm.MD5)).get().asString()
                .startsWith("That hash has 64 hex digits, but an MD5 hash has 32.");
        assertThat(found("MD5 (x) = " + "a".repeat(32)).problemWith(HashAlgorithm.SHA_256))
                .contains("The pasted line is an MD5 hash, not SHA-256. Choose MD5.");
    }

    @Test
    void warnsRatherThanRefusesWhenTheNameDiffers() {
        assertThat(found(SHA + "  other.iso").nameWarning("ubuntu.iso")).contains(
                "The pasted line is for other.iso, but the file chosen is ubuntu.iso. Check it's the right hash.");
        assertThat(found(SHA + "  ubuntu.iso").nameWarning("ubuntu.iso")).isEmpty();
        assertThat(found(SHA).nameWarning("ubuntu.iso")).isEmpty();
    }

    @Test
    void namesAlgorithmsAsToolsAndFilesWriteThem() {
        assertThat(HashAlgorithm.fromName("sha256sum")).contains(HashAlgorithm.SHA_256);
        assertThat(HashAlgorithm.fromName("SHA512SUMS")).contains(HashAlgorithm.SHA_512);
        assertThat(HashAlgorithm.fromName("SHA2-384")).contains(HashAlgorithm.SHA_384);
        assertThat(HashAlgorithm.fromName("SHA512/256")).contains(HashAlgorithm.SHA_512_256);
        assertThat(HashAlgorithm.fromName("sha3-224")).contains(HashAlgorithm.SHA3_224);
        assertThat(HashAlgorithm.fromName("MD5SUMS")).contains(HashAlgorithm.MD5);
        assertThat(HashAlgorithm.fromName("SHA-1")).contains(HashAlgorithm.SHA_1);
        assertThat(HashAlgorithm.fromName("SHA384")).contains(HashAlgorithm.SHA_384);
        assertThat(HashAlgorithm.fromName("sha384sum")).contains(HashAlgorithm.SHA_384);
        assertThat(HashAlgorithm.fromName("SHA-3-512")).contains(HashAlgorithm.SHA3_512);
        assertThat(HashAlgorithm.fromName("SHA3_384")).contains(HashAlgorithm.SHA3_384);
        assertThat(HashAlgorithm.fromName("BLAKE2")).isEmpty();
        assertThat(HashAlgorithm.MD5.caution()).contains(HashAlgorithm.MD5_WARNING);
        assertThat(HashAlgorithm.SHA_1.caution()).contains(HashAlgorithm.SHA1_NOTE);
        assertThat(HashAlgorithm.SHA_256.caution()).isEmpty();
    }
}
