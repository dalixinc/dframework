package com.dframework.core.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.DFramework;

/** Exports of App Decks that are programs of their own: what can be made, and what's in it. */
class OwnExportTest {

    /** Its server's main class is any that's here, as it isn't started. */
    private static final OwnProgram SKETCH = program(DFramework.class.getName());

    @TempDir
    Path temp;

    private static OwnProgram program(String server) {
        return new OwnProgram("sketch", "Sketch Pad", "paint", Map.of(), "It opens.",
                Optional.of(new OwnProgram.Server(server, "sketch", 8700, "does the sketching")));
    }

    private Path site() throws Exception {
        Path site = temp.resolve("site");
        Files.createDirectories(site.resolve("sketch"));
        Files.writeString(site.resolve("sketch/index.html"), "the page");
        return site;
    }

    @Test
    void saysWhyAKindCantBeMade() throws Exception {
        OwnExport server = OwnExport.onServer(SKETCH, WebBuild.built(site(), Optional.of("It's an old build.")));
        assertThat(server.cannot(ExportKind.WEB)).isEmpty();
        assertThat(server.warning(ExportKind.WEB)).contains("It's an old build.");
        assertThat(server.cannot(ExportKind.DESKTOP)).get().asString().contains("In Sketch Pad for Swing or JavaFX, choose File › Export Sketch Pad.");
        assertThat(server.first()).contains(ExportKind.WEB);
        assertThatThrownBy(() -> server.export(ExportKind.NATIVE, temp.resolve("x.zip"), false, line -> { }))
                .isInstanceOf(ExportException.class).hasMessageContaining("from the browser");

        OwnExport unbuilt = OwnExport.onServer(SKETCH, WebBuild.notThere("Build it first."));
        assertThat(unbuilt.cannot(ExportKind.WEB)).contains("Build it first.");
        assertThat(unbuilt.first()).isEmpty();
        OwnExport without = OwnExport.onServer(program("com.example.NotHere"), WebBuild.built(temp, Optional.empty()));
        assertThat(without.cannot(ExportKind.WEB)).contains("This copy of Sketch Pad hasn't got its web server in it.");
    }

    @Test
    void findsJarsThatOnlyJavasServicesName() throws Exception {
        Path reader = temp.resolve("reader.jar");
        Path other = temp.resolve("other.jar");
        for (Path jar : java.util.List.of(reader, other)) {
            try (var out = new java.util.jar.JarOutputStream(Files.newOutputStream(jar))) {
                out.putNextEntry(new java.util.jar.JarEntry("META-INF/services/"
                        + (jar == reader ? "javax.xml.stream.XMLInputFactory" : "com.example.Service")));
                out.write("com.example.Provider".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        assertThat(RuntimeJars.of(java.util.List.of(reader, other), "1").jdkProviders()).extracting(RuntimeJars.Unit::name)
                .containsExactly("reader.jar");
    }

    @Test
    void findsTheSiteInEachLayout() throws Exception {
        Path beside = temp.resolve("master/sketch-web");
        Files.createDirectories(beside.resolve("site/sketch"));
        Files.writeString(beside.resolve("site/sketch/index.html"), "a download's");
        Path jars = Files.createDirectories(temp.resolve("master/lib"));
        assertThat(OwnSite.find(SKETCH, List.of(jars.resolve("a.jar"))).web()).contains(beside.resolve("site"));

        Path web = temp.resolve("repository/web");
        Path classes = Files.createDirectories(temp.resolve("repository/module/build/classes"));
        Files.createDirectories(web.resolve("src"));
        Files.writeString(web.resolve("package.json"), "{}");
        assertThat(OwnSite.find(SKETCH, List.of(classes)).problem()).contains("npm run build").contains(web.toString());
        Files.createDirectories(web.resolve("dist/sketch"));
        Files.writeString(web.resolve("dist/sketch/index.html"), "built");
        assertThat(OwnSite.find(SKETCH, List.of(classes)).web()).contains(web.resolve("dist"));
        assertThat(OwnSite.find(SKETCH, List.of(temp.resolve("empty/lib/a.jar"))).problem())
                .isEqualTo("This copy of Sketch Pad hasn't got the browser version in it.");
    }

    @Test
    void takesAFilesPlaceAsItsTyped() throws Exception {
        assertThat(OwnExport.place(temp.resolve("a") + " ")).isEqualTo(temp.resolve("a.zip"));
        assertThat(OwnExport.place(temp.resolve("a.ZIP").toString())).isEqualTo(temp.resolve("a.ZIP"));
        assertThatThrownBy(() -> OwnExport.place(" ")).hasMessageContaining("Say where");
        assertThatThrownBy(() -> OwnExport.place(temp.toString())).hasMessageContaining("is a folder");
        assertThatThrownBy(() -> OwnExport.place("a.zip")).hasMessageContaining("which folder");
    }

    @Test
    void neverWritesOverAFileUnlessAsked() throws Exception {
        OwnExport export = OwnExport.onServer(SKETCH, WebBuild.built(site(), Optional.empty()));
        Path zip = Files.writeString(temp.resolve("mine.zip"), "someone's file");
        assertThatThrownBy(() -> export.export(ExportKind.WEB, zip, false, line -> { })).isInstanceOf(ExportException.class);
        assertThat(zip).hasContent("someone's file");
        assertThat(export.export(ExportKind.WEB, zip, true, line -> { }).contents())
                .contains("Sketch Pad for the web: its page, and the small server that does the sketching", "The page in site/: 1 files");
    }

    @Test
    void itsAppDeckFileComesFromTheCommandLineOrTheExport() {
        assertThat(AppDeckFile.given(List.of("--applet", "a.json"))).contains(Path.of("a.json"));
        assertThat(AppDeckFile.given(List.of("--applet"))).isEmpty();
        System.setProperty(AppDeckFile.PROPERTY, "b.json");
        try {
            assertThat(AppDeckFile.given(List.of())).contains(Path.of("b.json"));
            assertThat(AppDeckFile.given(List.of("--applet", "a.json"))).contains(Path.of("a.json"));
        } finally {
            System.clearProperty(AppDeckFile.PROPERTY);
        }
    }

    @Test
    void makesAnIconFileForEachSystem() throws Exception {
        byte[] ico = Files.readAllBytes(AppIcon.write("export", "windows", temp));
        ByteBuffer file = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN);
        assertThat(new int[] {file.getShort(0), file.getShort(2)}).containsExactly(0, 1);
        for (int i = 0; i < file.getShort(4); i++) {
            int entry = 6 + 16 * i;
            var picture = ImageIO.read(new ByteArrayInputStream(ico, file.getInt(entry + 12), file.getInt(entry + 8)));
            assertThat(picture.getWidth()).isEqualTo(ico[entry]);
        }
        byte[] icns = Files.readAllBytes(AppIcon.write("export", "macos", temp));
        assertThat(new String(icns, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("icns");
        assertThat(ByteBuffer.wrap(icns).getInt(4)).isEqualTo(icns.length);
        assertThat(new String(icns, 8, 4, StandardCharsets.US_ASCII)).isEqualTo("ic11");
        assertThat(ImageIO.read(AppIcon.write("export", "linux", temp).toFile()).getWidth()).isEqualTo(64);
    }

    @Test
    void theRunScriptsSayWhenJavaIsMissing() {
        String sh = Desktop.runSh("Sketch Pad", "Sketch Pad", "-version");
        assertThat(sh).contains("Sketch Pad needs Java 21 or newer", "README.txt", "read -r answer").endsWith("exec \"$java\" -version\n");
        String bat = Desktop.runBat("Sketch Pad", "Sketch Pad", "-version");
        assertThat(bat).contains("echo Sketch Pad needs Java 21 or newer", "README.txt", "    pause\n", "\"%JAVA%\" -version\n",
                "%JAVA_HOME%\\bin\\java.exe", "java\\.specification\\.version = 2[1-9]");
        // A ) in an echo would end cmd's if.
        assertThat(bat.lines().filter(line -> line.startsWith("    echo"))).noneMatch(line -> line.contains(")"));
    }
}
