package com.dframework.core.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.export.OwnPrograms;
import com.dframework.core.login.OwnerSetting;
import com.dframework.core.login.WebLogin;
import com.dframework.core.login.WebLogin.Reach;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Hosted mode's settings. Each App Deck's web tests, and container/check.sh, start their servers with them. */
class HostingTest {

    @TempDir
    Path folder;

    private Map<String, String> settings(String... more) {
        Map<String, String> settings = new HashMap<>(Map.of(Hosting.HOSTED, "yes", Hosting.PORT, "8080", Hosting.ADDRESSES, "paint.example.com",
                OwnerSetting.NAME, "dana", OwnerSetting.PASSWORD, "correct horse", Hosting.DATA, folder.toString()));
        for (int i = 0; i < more.length; i += 2) {
            settings.put(more[i], more[i + 1]);
        }
        return settings;
    }

    private Hosting hosting(String... more) throws HostingException {
        return Hosting.read(OwnPrograms.DPAINT, settings(more)).orElseThrow();
    }

    @Test
    void itsOnlyOnWhenAskedFor() throws Exception {
        assertThat(Hosting.read(OwnPrograms.DPAINT, Map.of(Hosting.PORT, "8080"))).isEmpty();
        assertThat(Hosting.read(OwnPrograms.DPAINT, settings(Hosting.HOSTED, "no"))).isEmpty();
        assertThatThrownBy(() -> hosting(Hosting.HOSTED, "maybe")).hasMessageContaining("yes or no");
    }

    @Test
    void theRestHasUsualValuesAndCanBeChanged() throws Exception {
        Hosting usual = hosting();
        assertThat(usual).extracting(Hosting::people, Hosting::uploadMb, Hosting::idle, Hosting::memoryMb, Hosting::visitorHeader)
                .containsExactly(20, 25, Duration.ofHours(2), 0, "X-Forwarded-For");
        Hosting changed = hosting(Hosting.MOST_PEOPLE, "5", Hosting.MOST_UPLOAD, "10", Hosting.IDLE, "15", Hosting.MEMORY, "1024",
                Hosting.VISITOR_HEADER, "X-Real-IP");
        assertThat(changed).extracting(Hosting::people, Hosting::uploadMb, Hosting::idle, Hosting::memoryMb, Hosting::visitorHeader)
                .containsExactly(5, 10, Duration.ofMinutes(15), 1024, "X-Real-IP");
        assertThat(changed.toString()).doesNotContain("correct horse");
    }

    @Test
    void everythingWrongIsSaidAtOnce() {
        assertThatThrownBy(() -> hosting(Hosting.PORT, "http", Hosting.ADDRESSES, "*.example.com", OwnerSetting.PASSWORD, "short",
                Hosting.DATA, "data", Hosting.MOST_PEOPLE, "0", Hosting.IDLE, "a while", Hosting.VISITOR_HEADER, "X Real"))
                .isInstanceOf(HostingException.class).hasMessageContainingAll("PORT must be", "*.example.com", "can't be used", "whole path",
                        Hosting.MOST_PEOPLE, Hosting.IDLE, Hosting.VISITOR_HEADER);
    }

    @Test
    void itAnswersOnlyItsOwnAddresses() throws Exception {
        Hosting hosting = hosting(Hosting.ADDRESSES, "https://Paint.Example.com/, localhost:8080");
        for (String its : List.of("paint.example.com", "PAINT.example.com:443", "paint.example.com.", "localhost", "localhost:9000")) {
            assertThat(hosting.answers(its)).as(its).isTrue();
        }
        for (String another : List.of("", "example.com", "x.paint.example.com", "paint.example.com.evil.example", "paint.example.com@evil.example",
                "paint.example.com,evil.example", "127.0.0.1", "[::1]")) {
            assertThat(hosting.answers(another)).as(another).isFalse();
        }
        assertThat(hosting.answers(null)).isFalse();
    }

    private static WebLogin.Caller caller(String header, String value) {
        return new WebLogin.Caller(name -> name.equalsIgnoreCase(header) ? value : null, List.of(), "10.0.0.1");
    }

    /** The proxy adds what it saw at the end. Anything before that is what the visitor sent. */
    @Test
    void aVisitorIsWhereTheProxySawThem() throws Exception {
        Optional<Hosting> hosting = Optional.of(hosting());
        for (String[] each : new String[][] {{"203.0.113.7", "203.0.113.7"}, {"1.2.3.4, 203.0.113.7", "203.0.113.7"}, {"203.0.113.7:51234", "203.0.113.7"},
                {"2001:db8:1:2:3:4:5:6", "20010db800010002::/64"}, {"[2001:db8:1:2:9:9:9:9]:443", "20010db800010002::/64"},
                {"::ffff:203.0.113.7", "203.0.113.7"}, {"made up", "10.0.0.1"}, {"evil.example", "10.0.0.1"}, {"", "10.0.0.1"}}) {
            assertThat(caller("X-Forwarded-For", each[0]).from(Reach.HOSTED, hosting)).as(each[0]).isEqualTo(each[1]);
        }
        // With another header in the settings, this one could be anyone's.
        Optional<Hosting> real = Optional.of(hosting(Hosting.VISITOR_HEADER, "X-Real-IP"));
        assertThat(caller("X-Forwarded-For", "203.0.113.7").from(Reach.HOSTED, real)).isEqualTo("10.0.0.1");
        assertThat(caller("X-Real-IP", "203.0.113.7").from(Reach.HOSTED, real)).isEqualTo("203.0.113.7");
        assertThat(caller("X-Forwarded-For", "203.0.113.7").from(Reach.NETWORK, Optional.empty())).as("no proxy").isEqualTo("10.0.0.1");
    }

    @Test
    void theCookieNeedsHttpsExceptOnTheComputerItsTriedOn() throws Exception {
        Optional<Hosting> hosting = Optional.of(hosting());
        assertThat(caller("Host", "paint.example.com").secure(hosting)).isTrue();
        assertThat(caller("Host", "localhost:8080").secure(hosting)).isFalse();
        assertThat(caller("Host", "localhost:8080").secure(Optional.empty())).isFalse();
        assertThat(caller("X-Forwarded-Proto", "https").secure(Optional.empty())).isTrue();
    }

    @Test
    void itsFolderIsHeldByOneCopy() throws Exception {
        Hosting hosting = hosting();
        try (HostedFolder first = HostedFolder.open(hosting)) {
            assertThat(first.folder()).isEqualTo(folder.resolve("dpaint")).isDirectory();
            assertThatThrownBy(() -> HostedFolder.open(hosting)).isInstanceOf(HostingException.class).hasMessageContaining("Another copy");
        }
        HostedFolder.open(hosting).close();
        try (var left = java.nio.file.Files.list(folder.resolve("dpaint"))) {
            assertThat(left).as("nothing left over from trying it").containsExactly(folder.resolve("dpaint").resolve(HostedFolder.LOCK));
        }
    }
}
