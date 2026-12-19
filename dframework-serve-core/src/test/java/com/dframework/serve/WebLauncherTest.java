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
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
            assertThat(launcher.requests()).isEqualTo(1);

            launcher.stop();
            assertThat(launcher.url()).isEmpty();
        }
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
