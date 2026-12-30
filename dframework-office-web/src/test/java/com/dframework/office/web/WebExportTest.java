package com.dframework.office.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.export.ExportKind;
import com.dframework.core.export.OwnExport;
import com.dframework.core.export.WebBuild;
import com.dframework.core.json.Json;
import com.dframework.core.login.WebLogin.Reach;
import com.dframework.office.OfficeInfo;
import com.dframework.dpaint.exported.Exported;
import com.dframework.dpaint.exported.WebLoginCheck;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Exports Office for the web, unzips it elsewhere, and runs the copy. The site is a small stand-in for web/dist. */
class WebExportTest {

    @TempDir
    Path temp;

    private Path site() throws Exception {
        Path site = temp.resolve("dist");
        Files.createDirectories(site.resolve("office"));
        Files.createDirectories(site.resolve("tracker"));
        Files.createDirectories(site.resolve("assets"));
        Files.createDirectories(site.resolve("icons/flat-light"));
        Files.writeString(site.resolve("office/index.html"), "<script src=\"../assets/office-1.js\"></script>");
        Files.writeString(site.resolve("tracker/index.html"), "another page");
        Files.writeString(site.resolve("assets/office-1.js"), "import './styles-1.js'");
        Files.writeString(site.resolve("assets/styles-1.js"), "shared");
        Files.writeString(site.resolve("assets/tracker-1.js"), "another page's");
        Files.writeString(site.resolve("icons/flat-light/help.svg"), "<svg/>");
        return site;
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void theWebZipServesThePageAndSetsOutPages() throws Exception {
        OwnExport export = OwnExport.onServer(OfficeInfo.PROGRAM, WebBuild.built(site(), Optional.empty()));
        Path folder = Exported.unzipped(export, ExportKind.WEB, temp);

        assertThat(folder.getFileName()).hasToString("office-web");
        assertThat(Exported.namesIn(folder)).containsExactlyInAnyOrder("CONTENTS.txt", "README.txt", "lib", "run.bat", "run.sh", "site");
        assertThat(Exported.namesIn(folder.resolve("site"))).containsExactly("assets", "icons", "office");
        assertThat(Exported.namesIn(folder.resolve("site/assets"))).containsExactly("office-1.js", "styles-1.js");
        assertThat(Exported.namesIn(folder.resolve("lib"))).allMatch(jar -> jar.startsWith("dframework-") || jar.matches("(pdfbox|fontbox|commons-logging).*"));
        assertThat(Exported.text(folder.resolve("README.txt"))).contains("a small Java program on this same computer sets out the pages",
                "keep that program's window open", "adoptium.net", "java -version", "double-click run.bat", "sh run.sh", "Ctrl+C",
                "Port 8600 is already in use", "--port 8700", "needs no internet");

        int port;
        try (ServerSocket free = new ServerSocket(0)) {
            port = free.getLocalPort();
        }
        Path output = temp.resolve("server.txt");
        Process server = Exported.start(Exported.script(folder, "--no-open", "--port", "" + port), folder,
                Map.of("JAVA_TOOL_OPTIONS", "-Duser.home=" + Files.createDirectories(temp.resolve("home"))), output);
        try {
            String url = "http://localhost:" + port + "/";
            for (int i = 0; i < 300 && server.isAlive() && !Files.readString(output).contains("Open " + url); i++) {
                Thread.sleep(100);
            }
            assertThat(Files.readString(output)).contains("Open " + url + " (this computer only)");
            assertThat(send(HttpRequest.newBuilder(URI.create(url + "office/"))).body()).contains("office-1.js");
            assertThat(send(HttpRequest.newBuilder(URI.create(url + "office-api/help"))).body()).contains("Office Help");
            HttpResponse<String> book = send(HttpRequest.newBuilder(URI.create(url + "office-api/book/start?name=Untitled"))
                    .header(VerbaApi.HEADER, "1").POST(HttpRequest.BodyPublishers.ofString("{}")));
            assertThat(book.statusCode()).as(book.body()).isEqualTo(200);
            assertThat(book.body()).contains("Sheet1");
            Map<?, ?> kinds = (Map<?, ?>) Json.parse(send(HttpRequest.newBuilder(URI.create(url + "office-api/export"))).body());
            // The copy can make another copy of itself, and says why it can't make the others.
            assertThat((List<?>) kinds.get("kinds")).extracting(kind -> ((Map<?, ?>) kind).get("cannot").toString().isEmpty())
                    .containsExactly(true, false, false);
        } finally {
            Exported.stop(server, output);
        }
    }

    @Test
    void theServerSendsTheZipOnlyToItsOwnPage() throws Exception {
        try (OfficeWeb web = OfficeWeb.start(new OfficeWeb.Options(0, true, Reach.LOCAL, Optional.of(site()), false), Clock.systemUTC(),
                WebLoginCheck.logins(OfficeInfo.PROGRAM, temp.resolve("logins")), WebLoginCheck.NO_OWNER)) {
            URI at = URI.create(web.url() + "office-api/export?kind=WEB");
            HttpRequest.Builder post = HttpRequest.newBuilder(at).POST(HttpRequest.BodyPublishers.ofString("{}"));
            assertThat(send(post).statusCode()).isEqualTo(403);
            HttpResponse<byte[]> zip = HttpClient.newHttpClient().send(post.header(VerbaApi.HEADER, "1").build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            assertThat(zip.statusCode()).isEqualTo(200);
            assertThat(zip.headers().firstValue("Content-Type")).contains("application/zip");
            assertThat(new String(zip.body(), StandardCharsets.ISO_8859_1)).startsWith("PK").contains("office-web/site/office/index.html");
            HttpResponse<String> desktop = send(HttpRequest.newBuilder(URI.create(web.url() + "office-api/export?kind=NATIVE"))
                    .header(VerbaApi.HEADER, "1").POST(HttpRequest.BodyPublishers.ofString("{}")));
            assertThat(desktop.statusCode()).isEqualTo(422);
            assertThat(desktop.body()).contains("can't be made from the browser");
        }
    }
}
