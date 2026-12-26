package com.dframework.serve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpHandler;

/** Finding DFramework Web's build and serving it, in a made-up repository in a temporary folder. */
class WebLauncherTest {

    @TempDir
    Path repo;

    private final HttpClient client = HttpClient.newHttpClient();

    /** A repository with a web folder, built or not, and a demo folder to start from. */
    private Path demoFolder(boolean built) throws IOException {
        Files.createDirectories(repo.resolve("web"));
        Files.writeString(repo.resolve("web/package.json"), "{}");
        if (built) {
            Files.createDirectories(repo.resolve("web/dist"));
            Files.writeString(repo.resolve("web/dist/index.html"), "<!DOCTYPE html><title>DFramework Web</title>");
        }
        return Files.createDirectories(repo.resolve("dframework-demo/build/install/lib"));
    }

    @Test
    void findsTheBuildAboveWhereItStarts() throws IOException {
        Path start = demoFolder(true);
        assertThat(WebLauncher.find(List.of(start))).isEqualTo(new WebLauncher.Built(repo.resolve("web/dist")));
    }

    @Test
    void saysWhenTheBuildIsOlderThanWhatItIsMadeFrom() throws IOException {
        Path start = demoFolder(true);
        Path built = repo.resolve("web/dist/index.html");
        Files.setLastModifiedTime(repo.resolve("web/package.json"), FileTime.from(Instant.now().minusSeconds(60)));
        Files.setLastModifiedTime(built, FileTime.from(Instant.now().minusSeconds(30)));
        assertThat(WebLauncher.find(List.of(start))).isEqualTo(new WebLauncher.Built(repo.resolve("web/dist")));

        // A git pull brings new web code after the build.
        Files.createDirectories(repo.resolve("web/src"));
        Files.writeString(repo.resolve("web/src/App.tsx"), "export {};");
        WebLauncher.Found found = WebLauncher.find(List.of(start));
        assertThat(found).isInstanceOfSatisfying(WebLauncher.Built.class, b -> {
            assertThat(b.changed()).contains(repo.resolve("web/src/App.tsx"));
            assertThat(b.status()).contains("built before the latest changes (App.tsx is newer)", "run npm run build in");
        });

        // Built again: up to date.
        Files.setLastModifiedTime(built, FileTime.from(Instant.now().plusSeconds(5)));
        assertThat(WebLauncher.find(List.of(start))).isEqualTo(new WebLauncher.Built(repo.resolve("web/dist")));

        // A new version, which the status bar shows, needs a build too.
        Files.writeString(repo.resolve("gradle.properties"), "version=9.9.9");
        Files.setLastModifiedTime(repo.resolve("gradle.properties"), FileTime.from(Instant.now().plusSeconds(10)));
        assertThat(((WebLauncher.Built) WebLauncher.find(List.of(start))).changed())
                .contains(repo.resolve("gradle.properties"));
    }

    @Test
    void specialRelativitysBackgroundChangedSinceTheBuildNeedsABuildToo() throws IOException {
        Path start = demoFolder(true);
        assertThat(((WebLauncher.Built) WebLauncher.find(List.of(start))).changed()).isEmpty();
        // The web's How it works is read from the desktop's file when it's built.
        Path background = repo.resolve(
                "dframework-relativity-core/src/main/resources/com/dframework/relativity/background.txt");
        Files.createDirectories(background.getParent());
        Files.writeString(background, "# What special relativity says\nNew words.\n");
        Files.setLastModifiedTime(background, FileTime.from(Instant.now().plusSeconds(10)));
        assertThat(((WebLauncher.Built) WebLauncher.find(List.of(start))).changed()).contains(background);
    }

    @Test
    void escapeVelocitysBackgroundChangedSinceTheBuildNeedsABuildToo() throws IOException {
        Path start = demoFolder(true);
        assertThat(((WebLauncher.Built) WebLauncher.find(List.of(start))).changed()).isEmpty();
        Path background = repo.resolve("dframework-escape-core/src/main/resources/com/dframework/escape/background.txt");
        Files.createDirectories(background.getParent());
        Files.writeString(background, "# Speed, not engines\nNew words.\n");
        Files.setLastModifiedTime(background, FileTime.from(Instant.now().plusSeconds(10)));
        assertThat(((WebLauncher.Built) WebLauncher.find(List.of(start))).changed()).contains(background);
    }

    @Test
    void springsTourChangedSinceTheBuildNeedsABuildToo() throws IOException {
        Path start = demoFolder(true);
        assertThat(((WebLauncher.Built) WebLauncher.find(List.of(start))).changed()).isEmpty();
        Path tour = repo.resolve("dframework-spring-core/src/main/resources/com/dframework/spring/tour.txt");
        Files.createDirectories(tour.getParent());
        Files.writeString(tour, "part p | A part | About it.\n");
        Files.setLastModifiedTime(tour, FileTime.from(Instant.now().plusSeconds(10)));
        assertThat(((WebLauncher.Built) WebLauncher.find(List.of(start))).changed()).contains(tour);
    }

    @Test
    void saysHowToBuildItIfItIsNotBuilt() throws IOException {
        Path start = demoFolder(false);
        WebLauncher.Found found = WebLauncher.find(List.of(start));
        assertThat(found).isEqualTo(new WebLauncher.NotBuilt(repo.resolve("web")));
        assertThat(found.status()).contains("npm run build");
    }

    @Test
    void saysWhereItLookedIfThereIsNoWebFolder() throws IOException {
        Path start = Files.createDirectories(repo.resolve("elsewhere"));
        WebLauncher.Found found = WebLauncher.find(List.of(start));
        assertThat(found).isInstanceOf(WebLauncher.Missing.class);
        assertThat(found.status()).contains(start.toString());
    }

    @Test
    void lookingFromTheJarsWorksWhenStartedElsewhere() throws IOException {
        Path jars = demoFolder(true);
        Path elsewhere = Files.createDirectories(repo.resolveSibling(repo.getFileName() + "-other"));
        assertThat(WebLauncher.find(List.of(elsewhere, jars))).isInstanceOf(WebLauncher.Built.class);
    }

    @Test
    void servesItOnThisComputerOnly() throws Exception {
        demoFolder(true);
        try (WebLauncher launcher = new WebLauncher()) {
            String url = launcher.start(repo.resolve("web/dist"));
            assertThat(url).startsWith("http://127.0.0.1:");
            HttpResponse<String> page = client.send(HttpRequest.newBuilder(URI.create(url)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(page.statusCode()).isEqualTo(200);
            assertThat(page.body()).contains("DFramework Web");

            // Opening it again uses the same server.
            assertThat(launcher.start(repo.resolve("web/dist"))).isEqualTo(url);
            assertThat(launcher.url()).contains(url);
            // A request is counted just after its answer goes out, so the count can be a moment behind the page.
            for (int i = 0; i < 200 && launcher.requests() == 0; i++) {
                Thread.sleep(10);
            }
            assertThat(launcher.requests()).isEqualTo(1);

            launcher.stop();
            assertThat(launcher.url()).isEmpty();
        }
    }

    @Test
    void answersItsApiBesideTheFilesOnlyWhenGivenOne() throws Exception {
        demoFolder(true);
        HttpHandler api = exchange -> {
            byte[] body = "{\"localDig\": true}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (exchange) {
                exchange.getResponseBody().write(body);
            }
        };
        try (WebLauncher launcher = new WebLauncher(api)) {
            String url = launcher.start(repo.resolve("web/dist"));
            assertThat(launcher.hasApi()).isTrue();
            assertThat(fetch(url + "dframework-api/status").body()).isEqualTo("{\"localDig\": true}");
            assertThat(fetch(url).body()).as("the files are still served").contains("DFramework Web");
        }
        // Without one, as on any other server, the address is just a file that isn't there.
        try (WebLauncher plain = new WebLauncher()) {
            String url = plain.start(repo.resolve("web/dist"));
            assertThat(fetch(url + "dframework-api/status").statusCode()).isEqualTo(404);
        }
    }

    private HttpResponse<String> fetch(String url) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void usesAnotherPortIfItsOwnIsTaken() throws Exception {
        demoFolder(true);
        ServerSocket taken;
        try {
            taken = new ServerSocket(WebLauncher.PORT, 1, InetAddress.getLoopbackAddress());
        } catch (IOException alreadyInUse) {
            taken = null;
        }
        assumeTrue(taken != null, "port " + WebLauncher.PORT + " is in use here already");
        try (ServerSocket holding = taken; WebLauncher launcher = new WebLauncher()) {
            String url = launcher.start(repo.resolve("web/dist"));
            assertThat(url).doesNotContain(":" + WebLauncher.PORT + "/");
            assertThat(holding.isBound()).isTrue();
        }
    }
}
