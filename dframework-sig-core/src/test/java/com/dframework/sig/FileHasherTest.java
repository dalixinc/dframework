package com.dframework.sig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileHasherTest {

    /** "abc" in every algorithm, as FIPS 180-4, FIPS 202 and RFC 1321 give it (and openssl agrees). */
    static final Map<HashAlgorithm, String> ABC = Map.ofEntries(
            Map.entry(HashAlgorithm.SHA_256, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),
            Map.entry(HashAlgorithm.SHA_512, "ddaf35a193617abacc417349ae20413112e6fa4e89a97ea20a9eeee64b55d39a"
                    + "2192992a274fc1a836ba3c23a3feebbd454d4423643ce80e2a9ac94fa54ca49f"),
            Map.entry(HashAlgorithm.SHA_384, "cb00753f45a35e8bb5a03d699ac65007272c32ab0eded1631a8b605a43ff5bed"
                    + "8086072ba1e7cc2358baeca134c825a7"),
            Map.entry(HashAlgorithm.SHA_224, "23097d223405d8228642a477bda255b32aadbce4bda0b3f7e36c9da7"),
            Map.entry(HashAlgorithm.SHA_1, "a9993e364706816aba3e25717850c26c9cd0d89d"),
            Map.entry(HashAlgorithm.SHA_512_256, "53048e2681941ef99b2e29b76b4c7dabe4c2d0c634fc6d46e0e2f13107e7af23"),
            Map.entry(HashAlgorithm.SHA3_256, "3a985da74fe225b2045c172d6bd390bd855f086e3e9d525b46bfe24511431532"),
            Map.entry(HashAlgorithm.SHA3_512, "b751850b1a57168a5693cd924b6b096e08f621827444f70d884f5d0240d2712e"
                    + "10e116e9192af3c91a7ec57647e3934057340b4cf408d5a56592f8274eec53f0"),
            Map.entry(HashAlgorithm.SHA3_384, "ec01498288516fc926459f58e2c6ad8df9b473cb0fc08c2596da7cf0e49be4b2"
                    + "98d88cea927ac7f539f1edf228376d25"),
            Map.entry(HashAlgorithm.SHA3_224, "e642824c3f8cf24ad09234ee7d3c766fc9a3a5168d0c94ad73b46fdf"),
            Map.entry(HashAlgorithm.MD5, "900150983cd24fb0d6963f7d28e17f72"));

    @TempDir
    Path dir;

    @Test
    void knowsAbcInEveryAlgorithmFromOneRead() throws Exception {
        Path file = Files.writeString(dir.resolve("abc.txt"), "abc");
        List<Long> seen = new ArrayList<>();

        Map<HashAlgorithm, String> hashes = new FileHasher().hash(file, EnumSet.allOf(HashAlgorithm.class),
                (read, size) -> seen.add(read));

        assertThat(hashes).isEqualTo(ABC);
        assertThat(ABC).hasSize(HashAlgorithm.values().length);
        ABC.forEach((a, hex) -> assertThat(hex).as(a.label()).hasSize(a.hexLength()));
        assertThat(seen).containsExactly(0L, 3L);
    }

    @Test
    void hashesAnEmptyFile() throws Exception {
        Path file = Files.createFile(dir.resolve("empty"));

        assertThat(new FileHasher().hash(file, HashAlgorithm.SHA_256, (r, s) -> { }))
                .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
        assertThat(new FileHasher().hash(file, HashAlgorithm.MD5, (r, s) -> { }))
                .isEqualTo("d41d8cd98f00b204e9800998ecf8427e");
    }

    @Test
    void readsAFileBiggerThanAChunkInChunksAndGetsTheSameHash() throws Exception {
        byte[] bytes = new byte[3 * FileHasher.CHUNK + 12_345];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i * 31 + i / 7);
        }
        Path file = Files.write(dir.resolve("big.bin"), bytes);
        List<long[]> seen = new ArrayList<>();

        String hash = new FileHasher().hash(file, HashAlgorithm.SHA_512, (read, size) -> seen.add(new long[] {read, size}));

        assertThat(hash).isEqualTo(FileHasher.hash(bytes, HashAlgorithm.SHA_512));
        assertThat(seen).hasSize(5);   // the start, then four chunks
        assertThat(seen.get(1)).containsExactly(FileHasher.CHUNK, bytes.length);
        assertThat(seen.get(4)).containsExactly(bytes.length, bytes.length);
    }

    @Test
    void cancellingGivesNoHashAtAll() throws Exception {
        Path file = Files.write(dir.resolve("data"), new byte[10_000]);
        FileHasher hasher = new FileHasher(1_000);

        assertThatThrownBy(() -> hasher.hash(file, HashAlgorithm.SHA_256, (read, size) -> {
            if (read >= 3_000) {
                hasher.cancel();
            }
        })).isInstanceOf(CancellationException.class);

        // And the same hasher works again afterwards.
        assertThat(hasher.hash(file, HashAlgorithm.SHA_256, (r, s) -> { }))
                .isEqualTo(FileHasher.hash(new byte[10_000], HashAlgorithm.SHA_256));
    }

    @Test
    void aCheckPassesMismatchesComputesOrCancelsAndIgnoresCase() throws Exception {
        Path file = Files.writeString(dir.resolve("abc.txt"), "abc");
        String sha = ABC.get(HashAlgorithm.SHA_256);

        assertThat(HashCheck.run(new FileHasher(), file, HashAlgorithm.SHA_256, Optional.of(sha.toUpperCase()),
                (r, s) -> { }).outcome()).isEqualTo(HashCheck.Outcome.PASS);
        HashCheck.Result wrong = HashCheck.run(new FileHasher(), file, HashAlgorithm.SHA_256,
                Optional.of(sha.replace('a', 'b')), (r, s) -> { });
        assertThat(wrong.outcome()).isEqualTo(HashCheck.Outcome.MISMATCH);
        assertThat(wrong.computed()).isEqualTo(sha);
        assertThat(HashCheck.run(new FileHasher(), file, HashAlgorithm.MD5, Optional.empty(), (r, s) -> { }))
                .extracting(HashCheck.Result::outcome, HashCheck.Result::computed)
                .containsExactly(HashCheck.Outcome.COMPUTED, ABC.get(HashAlgorithm.MD5));

        FileHasher hasher = new FileHasher(1);
        HashCheck.Result stopped = HashCheck.run(hasher, file, HashAlgorithm.SHA_256, Optional.of(sha),
                (read, size) -> hasher.cancel());
        assertThat(stopped.outcome()).isEqualTo(HashCheck.Outcome.CANCELLED);
        assertThat(stopped.computed()).isEmpty();
        assertThat(HashReport.status(stopped).headline()).isEqualTo("Cancelled");
    }

    @Test
    void saysPlainlyWhenTheFileCantBeRead() throws Exception {
        HashCheck.Result missing = HashCheck.run(new FileHasher(), dir.resolve("nope.iso"), HashAlgorithm.SHA_256,
                Optional.empty(), (r, s) -> { });
        assertThat(missing.outcome()).isEqualTo(HashCheck.Outcome.UNREADABLE);
        assertThat(missing.problem()).startsWith("There's no file at ").endsWith("nope.iso.");

        HashCheck.Result folder = HashCheck.run(new FileHasher(), dir, HashAlgorithm.SHA_256, Optional.empty(),
                (r, s) -> { });
        assertThat(folder.problem()).endsWith("is a folder. Choose the file to check itself.");
        assertThat(FileCheck.problem("  ", "the signature file")).contains("Choose the signature file.");
    }

    @Test
    void worksWithSpacesAndNonEnglishNames() throws Exception {
        Path file = Files.writeString(dir.resolve("Ünïcode fïle — 下载.txt"), "abc", StandardCharsets.UTF_8);

        assertThat(HashCheck.run(new FileHasher(), file, HashAlgorithm.SHA3_256,
                Optional.of(ABC.get(HashAlgorithm.SHA3_256)), (r, s) -> { }).outcome())
                .isEqualTo(HashCheck.Outcome.PASS);
    }
}
