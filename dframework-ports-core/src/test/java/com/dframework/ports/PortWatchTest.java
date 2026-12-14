package com.dframework.ports;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.dframework.core.exec.CommandRunner;

class PortWatchTest {

    /** Real `ss -tunapH` lines, from iproute2 6.1. */
    static final List<String> SS = List.of(
            "udp UNCONN     0      0                   0.0.0.0:37341            0.0.0.0:*                                                   ",
            "udp ESTAB      0      0             192.168.1.111:37532      160.79.104.10:443   users:((\"vivaldi\",pid=2385212,fd=29))         ",
            "udp UNCONN     0      0             127.0.0.53%lo:53               0.0.0.0:*                                                   ",
            "udp ESTAB      0      0      192.168.1.111%enp0s3:68           192.168.1.1:67                                                  ",
            "udp UNCONN     0      0                         *:44579                  *:*     users:((\"java\",pid=2380105,fd=618))           ",
            "udp UNCONN     0      0                      [::]:5353                [::]:*                                                   ",
            "tcp LISTEN     0      4096                0.0.0.0:22               0.0.0.0:*                                                   ",
            "tcp LISTEN     0      511               127.0.0.1:43059            0.0.0.0:*     users:((\"code\",pid=2381021,fd=43))            ",
            "tcp LISTEN     0      50                    [::1]:8000                [::]:*     users:((\"Web Content\",pid=77,fd=3),(\"other\",pid=78,fd=3))",
            "tcp ESTAB      0      0             192.168.1.111:50104      160.79.104.10:443   users:((\"brave\",pid=2407670,fd=33))",
            "tcp TIME-WAIT  0      0                 127.0.0.1:41000          127.0.0.1:8000");

    private static CommandRunner.Outcome ok(List<String> lines) {
        return new CommandRunner.Outcome(0, 12, false, false, lines);
    }

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void readsEverySsLineIncludingScopesIpv6AndProgramsWithSpaces() {
        List<PortSocket> sockets = SocketParsers.ss(SS);
        assertThat(sockets).hasSize(11);

        PortSocket dns = sockets.get(2);
        assertThat(dns.localAddress()).isEqualTo("127.0.0.53");
        assertThat(dns.localPort()).isEqualTo(53);
        assertThat(dns.isListening()).isTrue();
        assertThat(dns.isLoopback()).isTrue();
        assertThat(dns.hasOwner()).isFalse();

        PortSocket dhcp = sockets.get(3);
        assertThat(dhcp.localAddress()).isEqualTo("192.168.1.111");
        assertThat(dhcp.isListening()).as("a UDP socket with a fixed other end").isFalse();
        assertThat(dhcp.remote()).isEqualTo("192.168.1.1:67");

        PortSocket mdns = sockets.get(5);
        assertThat(mdns.localAddress()).isEqualTo("::");
        assertThat(mdns.isEverywhere()).isTrue();
        assertThat(mdns.local()).isEqualTo("[::]:5353");
        assertThat(mdns.remote()).isEmpty();

        PortSocket dev = sockets.get(8);
        assertThat(dev.program()).isEqualTo("Web Content");
        assertThat(dev.pid()).as("the first of several owners").isEqualTo(77);
        assertThat(dev.local()).isEqualTo("[::1]:8000");
        assertThat(dev.isLoopback()).isTrue();

        PortSocket brave = sockets.get(9);
        assertThat(brave.state()).isEqualTo("ESTAB");
        assertThat(brave.isListening()).isFalse();
        assertThat(brave.program()).isEqualTo("brave");
        assertThat(brave.remote()).isEqualTo("160.79.104.10:443");
    }

    @Test
    void skipsLinesItCantRead() {
        assertThat(SocketParsers.ss(List.of("", "Netid State Recv-Q", "tcp LISTEN 0 1 nonsense here",
                "raw UNCONN 0 0 *:1 *:*"))).isEmpty();
    }

    @Test
    void readsTheWindowsScriptsLines() {
        List<String> lines = List.of(
                "﻿tcp\tListen\t0.0.0.0\t135\t0.0.0.0\t0\t1044\tsvchost",
                "tcp\tEstablished\t192.168.1.20\t50322\t140.82.112.3\t443\t8812\tchrome\r",
                "tcp\tBound\t0.0.0.0\t50400\t0.0.0.0\t0\t8812\tchrome",
                "tcp\tListen\t::1\t5432\t::\t0\t4\tSystem",
                "udp\t\t0.0.0.0\t5353\t*\t0\t2200\t",
                "WARNING: something else");
        List<PortSocket> sockets = SocketParsers.windows(lines);
        assertThat(sockets).extracting(PortSocket::state).containsExactly("LISTEN", "ESTAB", "LISTEN", "UNCONN");
        assertThat(sockets.get(0).program()).isEqualTo("svchost");
        assertThat(sockets.get(0).isEverywhere()).isTrue();
        assertThat(sockets.get(1).remote()).isEqualTo("140.82.112.3:443");
        assertThat(sockets.get(1).program()).as("carriage return dropped").isEqualTo("chrome");
        assertThat(sockets.get(2).local()).isEqualTo("[::1]:5432");
        assertThat(sockets.get(3).isListening()).isTrue();
        assertThat(sockets.get(3).program()).isEmpty();
        assertThat(sockets.get(3).pid()).isEqualTo(2200);
    }

    @Test
    void runsSsInTheCLocaleOnLinux() throws Exception {
        List<List<String>> ran = new ArrayList<>();
        List<Map<String, String>> envs = new ArrayList<>();
        PortWatch watch = new PortWatch(false, (command, env) -> {
            ran.add(command);
            envs.add(env);
            return ok(SS);
        }, CLOCK);

        PortWatch.Scan scan = watch.scan();

        assertThat(ran).containsExactly(List.of("ss", "-tunapH"));
        assertThat(envs.get(0)).containsEntry("LC_ALL", "C");
        assertThat(scan.succeeded()).isTrue();
        assertThat(scan.sockets()).hasSize(11);
        assertThat(scan.taken()).isEqualTo(CLOCK.instant());
        assertThat(scan.command()).isEqualTo("ss -tunapH");
        assertThat(scan.withoutOwner()).isEqualTo(6);
    }

    @Test
    void runsPowerShellWithoutDoubleQuotesOnWindows() throws Exception {
        List<List<String>> ran = new ArrayList<>();
        PortWatch watch = new PortWatch(true, (command, env) -> {
            ran.add(command);
            return ok(List.of("tcp\tListen\t0.0.0.0\t445\t0.0.0.0\t0\t4\tSystem"));
        }, CLOCK);

        PortWatch.Scan scan = watch.scan();

        assertThat(ran.get(0)).startsWith("powershell.exe", "-NoProfile", "-NonInteractive", "-Command");
        assertThat(ran.get(0).get(4)).doesNotContain("\"").contains("Get-NetTCPConnection", "Get-NetUDPEndpoint");
        assertThat(scan.sockets()).singleElement().extracting(PortSocket::localPort).isEqualTo(445);
    }

    @Test
    void aMissingProgramIsAFailedScanNotAnException() throws Exception {
        PortWatch watch = new PortWatch(false, (command, env) -> {
            throw new IOException("Cannot run program \"ss\": error=2, No such file or directory");
        }, CLOCK);

        PortWatch.Scan scan = watch.scan();

        assertThat(scan.succeeded()).isFalse();
        assertThat(scan.sockets()).isEmpty();
        assertThat(PortsReport.summary(scan)).startsWith("Couldn't list ports: Cannot run program");
    }

    @Test
    void theRealCommandRunsHere() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(PortWatch.isSupported(), "Port Watch is for Linux, with ss, and Windows");
        PortWatch.Scan scan = new PortWatch().scan();
        assertThat(scan.succeeded()).as(String.join("\n", scan.outcome().lines())).isTrue();
        if (PortWatch.isWindows()) {
            assertThat(scan.sockets()).as("Windows always listens on something").anyMatch(PortSocket::isListening);
        }
    }
}
