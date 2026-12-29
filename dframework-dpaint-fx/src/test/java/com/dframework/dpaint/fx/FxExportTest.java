package com.dframework.dpaint.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.export.ExportKind;
import com.dframework.core.export.OwnExport;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.exported.Exported;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Exports the JavaFX DPaint, unzips it elsewhere, and uses the copy. */
class FxExportTest {

    private static boolean display;

    @TempDir
    Path temp;

    @BeforeAll
    static void lookForADisplay() {
        display = Exported.WINDOWS || !Exported.LINUX || System.getenv("DISPLAY") != null || System.getenv("WAYLAND_DISPLAY") != null;
    }

    private Path picture() throws Exception {
        Path file = temp.resolve("holiday.png");
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        return file;
    }

    private void used(Exported.Run run, Path picture) throws Exception {
        assertThat(run.exit()).as(run.output()).isZero();
        List<String> saw = Exported.saw(run);
        assertThat(saw).as(run.output()).hasSize(10);
        assertThat(saw.get(0)).startsWith("window ").contains("DPaint").endsWith("icons true");
        assertThat(saw.get(1)).contains("New..., Open...", "Save As..., Export DPaint…");
        assertThat(saw.get(2)).isEqualTo("Admin DPaint Help, Export DPaint, About DPaint");
        assertThat(saw.get(3)).startsWith("opened holiday.png").contains("40 × 30");
        assertThat(saw.get(4)).startsWith("saved holiday.png");
        assertThat(saw.subList(5, 8)).containsExactly("asked about the changes", "still open true", "DPaint Help");
        assertThat(saw.get(8)).startsWith("about ").contains("DPaint");
        // A copy says what it hasn't got.
        assertThat(saw.get(9)).contains("This copy of DPaint hasn't got its web server in it.");
        assertThat(ImageIO.read(picture.toFile()).getWidth()).isEqualTo(30);   // it was turned
    }

    @Test
    void theDesktopZipIsDPaintItself() throws Exception {
        Path folder = Exported.unzipped(DPaintFxApp.export(DPaintInfo.deck(null)), ExportKind.DESKTOP, temp);

        assertThat(folder.getFileName().toString()).startsWith("dpaint-javafx-");
        assertThat(Exported.namesIn(folder)).containsExactlyInAnyOrder("CONTENTS.txt", "README.txt", "applets", "lib", "run.bat", "run.sh");
        assertThat(Exported.namesIn(folder.resolve("applets"))).containsExactly("dpaint.json");
        assertThat(Exported.namesIn(folder.resolve("lib"))).allMatch(jar -> jar.endsWith(".jar"))
                .noneMatch(jar -> jar.contains("junit") || jar.contains("dpaint-web") || jar.contains("demo"))
                .anyMatch(jar -> jar.startsWith("javafx-graphics")).anyMatch(jar -> jar.startsWith("dframework-kb-"));
        assertThat(Exported.text(folder.resolve("README.txt"))).contains("1. Install Java 21 or newer", "adoptium.net", "java -version",
                "To stop it", "It was made for", "If it doesn't start").doesNotContain("8500");
        assertThat(Exported.text(folder.resolve("run.bat"))).contains("pause", "README.txt", "com.dframework.dpaint.fx.DPaintFx");

        assumeTrue(display, "needs a display");
        Path picture = picture();
        Path agent = Exported.agent(temp, FxProbe.class);
        used(Exported.run(Exported.script(folder), folder, Map.of("JAVA_TOOL_OPTIONS", "-javaagent:" + agent + "=" + FxProbe.class.getName()
                + "," + picture)), picture);
    }

    @Test
    void theZipWithJavaIncludedStartsByItself() throws Exception {
        OwnExport export = DPaintFxApp.export(DPaintInfo.deck(null));
        assumeTrue(export.cannot(ExportKind.NATIVE).isEmpty(), "needs a full JDK");
        Path folder = Exported.unzipped(export, ExportKind.NATIVE, temp);
        assertThat(Exported.text(folder.resolve("README.txt"))).contains("you don't need to install Java", "To stop it")
                .doesNotContain("adoptium");

        assumeTrue(display, "needs a display");
        Path picture = picture();
        useNative(folder, FxProbe.class, picture, temp);
        used(Exported.run(List.of(launcher(folder).toString()), folder, Map.of("JAVA_HOME", "")), picture);
    }

    private static Path launcher(Path folder) {
        return folder.resolve(Exported.WINDOWS ? "DPaint/DPaint.exe" : Exported.LINUX ? "DPaint/bin/DPaint" : "DPaint.app/Contents/MacOS/DPaint");
    }

    /** Has the copy's own launcher start the probe, which starts DPaint. Its Java can't use an agent. */
    private static void useNative(Path folder, Class<?> probe, Path picture, Path temp) throws Exception {
        Path app = folder.resolve(Exported.WINDOWS ? "DPaint/app" : Exported.LINUX ? "DPaint/lib/app" : "DPaint.app/Contents/app");
        Files.copy(Exported.agent(temp, probe), app.resolve("probe.jar"));
        Path settings = app.resolve("DPaint.cfg");
        String was = Files.readString(settings);
        assertThat(was).contains("app.mainclass=com.dframework.dpaint.fx.DPaintFx");
        Files.writeString(settings, was.replace("app.mainclass=com.dframework.dpaint.fx.DPaintFx",
                        "app.mainclass=" + probe.getName() + "\napp.classpath=$APPDIR" + File.separator + "probe.jar")
                .replace("[JavaOptions]", "[JavaOptions]\njava-options=-Dprobe.picture=" + picture));
    }
}
