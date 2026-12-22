package com.dframework.core.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.DFramework;

/** The parts of Export App Deck that need no Cartridges: reading class files, choosing jars, and safe zips. */
class ExportPartsTest {

    @TempDir
    Path temp;

    @Test
    void readsThePackagesAClassUses() throws Exception {
        byte[] bytes;
        try (InputStream in = ExportZip.class.getResourceAsStream("ExportZip.class")) {
            bytes = in.readAllBytes();
        }
        assertThat(ClassReferences.packagesUsed(bytes))
                .contains("java.nio.file", "java.nio.file.attribute", "java.util.function", "com.dframework.core.export")
                .doesNotContain("com.example");
        assertThatThrownBy(() -> ClassReferences.packagesUsed(new byte[] {1, 2, 3, 4})).hasMessageContaining("class file");
    }

    @Test
    void turnsAGradleModulesFoldersIntoOneJarNamedAsItsOwnWouldBe() throws Exception {
        RuntimeJars jars = RuntimeJars.ofThisProgram("9.9.9");
        Path classes = Path.of("build", "classes", "java", "main").toAbsolutePath();
        RuntimeJars.Unit core = jars.unitAt(classes).orElseThrow();

        assertThat(core.isFolder()).isTrue();
        assertThat(core.name()).isEqualTo("dframework-core-9.9.9.jar");
        assertThat(core.module()).contains("com.dframework.core");
        assertThat(core.paths()).contains(Path.of("build", "resources", "main").toAbsolutePath());

        // These tests' own classes are in the same packages; an export never has them on its path.
        RuntimeJars.Unit tests = jars.unitAt(Path.of("build", "classes", "java", "test").toAbsolutePath()).orElseThrow();
        RuntimeJars.Needs needs = jars.needs(List.of(core), List.of(tests));
        assertThat(needs.units()).as("the core needs nothing but Java").containsExactly(core);
        assertThat(needs.jdkModules()).contains("java.base", "java.prefs");

        Path jar = RuntimeJars.writeJar(core, temp);
        try (JarFile file = new JarFile(jar.toFile())) {
            assertThat(file.getJarEntry("module-info.class")).isNotNull();
            assertThat(file.getJarEntry("com/dframework/core/version.properties")).as("its resources too").isNotNull();
            assertThat(file.getJarEntry("com/dframework/core/export/RuntimeJars.class")).isNotNull();
            assertThat(file.getManifest()).isNotNull();
        }
    }

    @Test
    void takesAFolderOfJarsOnThePathAsItsJars() throws Exception {
        Path lib = Files.createDirectories(temp.resolve("lib"));
        Path core = RuntimeJars.writeJar(RuntimeJars.ofThisProgram("1.0").unitAt(
                Path.of("build", "classes", "java", "main").toAbsolutePath()).orElseThrow(), lib);

        RuntimeJars jars = RuntimeJars.of(List.of(lib), "1.0");

        assertThat(jars.units()).extracting(RuntimeJars.Unit::name).containsExactly(core.getFileName().toString());
        assertThat(jars.units().get(0).isFolder()).isFalse();
        assertThat(jars.units().get(0).module()).contains("com.dframework.core");
    }

    @Test
    void namesAJarWithoutAModuleInfoAsJavaWouldOnTheModulePath() throws Exception {
        // From its manifest, as Joda-Time's says org.joda.time.
        Manifest named = new Manifest();
        named.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        named.getMainAttributes().putValue("Automatic-Module-Name", "org.example.named");
        Path lib = Files.createDirectories(temp.resolve("lib"));
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(lib.resolve("named-lib-2.15.1.jar")), named)) {
            jar.putNextEntry(new JarEntry("org/example/named/A.class"));
            jar.write(new byte[0]);
            jar.closeEntry();
        }
        // From its file name, as Kunststoff's has to be.
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(lib.resolve("plain_old-lib-1.4.jar")))) {
            jar.putNextEntry(new JarEntry("plain/B.class"));
            jar.write(new byte[0]);
            jar.closeEntry();
        }

        RuntimeJars jars = RuntimeJars.of(List.of(lib), "1.0");

        assertThat(jars.units()).extracting(u -> u.name() + " " + u.module().orElse("-"))
                .containsExactlyInAnyOrder("named-lib-2.15.1.jar org.example.named", "plain_old-lib-1.4.jar plain.old.lib");
        assertThat(RuntimeJars.automaticModuleName("joda-time-2.15.1.jar", null)).contains("joda.time");
        assertThat(RuntimeJars.automaticModuleName("kunststoff.jar", null)).contains("kunststoff");
        assertThat(RuntimeJars.automaticModuleName("anthropic-java-core-3.15.0.jar", null)).contains("anthropic.java.core");
        assertThat(RuntimeJars.automaticModuleName("-.jar", null)).isEmpty();
    }

    /**
     * A module that uses a JDK service, such as java.sql.Driver, brings every jar that provides it, even one with
     * no module name, as MySQL's driver is. DFramework's own services aren't bound: Cartridges are chosen.
     */
    @Test
    void bindsTheJdksServicesAsJavaWouldButNotDFrameworksOwn() throws Exception {
        Path src = Files.createDirectories(temp.resolve("src"));
        Files.writeString(src.resolve("module-info.java"),
                "module org.example.engine { requires java.sql; uses java.sql.Driver; uses org.example.engine.Thing; "
                        + "exports org.example.engine; }");
        Files.createDirectories(src.resolve("org/example/engine"));
        Files.writeString(src.resolve("org/example/engine/Thing.java"), "package org.example.engine; public interface Thing {}");
        Path classes = Files.createDirectories(temp.resolve("classes"));
        int made = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(),
                src.resolve("module-info.java").toString(), src.resolve("org/example/engine/Thing.java").toString());
        assertThat(made).isZero();
        Path lib = Files.createDirectories(temp.resolve("lib"));
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(lib.resolve("engine-1.0.jar")))) {
            for (String name : List.of("module-info.class", "org/example/engine/Thing.class")) {
                jar.putNextEntry(new JarEntry(name));
                Files.copy(classes.resolve(name), jar);
                jar.closeEntry();
            }
        }
        jarWithService(lib.resolve("some-driver-9.0.jar"), "java.sql.Driver", "com.some.Driver");
        jarWithService(lib.resolve("a-thing-1.0.jar"), "org.example.engine.Thing", "com.athing.Impl");
        jarWithService(lib.resolve("unrelated-1.0.jar"), "java.util.spi.ToolProvider", "com.other.Tool");

        RuntimeJars jars = RuntimeJars.of(List.of(lib), "1.0");
        RuntimeJars.Unit engine = jars.units().stream().filter(u -> u.name().startsWith("engine")).findFirst().orElseThrow();

        assertThat(jars.needs(List.of(engine), List.of()).units()).extracting(RuntimeJars.Unit::name)
                .containsExactly("engine-1.0.jar", "some-driver-9.0.jar");
    }

    private static void jarWithService(Path path, String service, String provider) throws Exception {
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(path))) {
            jar.putNextEntry(new JarEntry("META-INF/services/" + service));
            jar.write((provider + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jar.closeEntry();
        }
    }

    @Test
    void knowsWhichGradleProjectAFolderIsFrom() {
        Path project = Path.of("/work", "dframework-os");
        assertThat(RuntimeJars.projectOf(project.resolve("build/classes/java/main"))).contains(project);
        assertThat(RuntimeJars.projectOf(project.resolve("build/resources/main"))).contains(project);
        assertThat(RuntimeJars.projectOf(Path.of("/work", "classes"))).isEmpty();
    }

    @Test
    void zipEntryNamesAreRelativeWithForwardSlashes() {
        assertThat(ExportZip.entryName(Path.of("disk-doctor-swing", "lib", "a.jar"))).isEqualTo("disk-doctor-swing/lib/a.jar");
        for (String bad : List.of("../evil.sh", "a/../../evil", "/etc/passwd", "C:", "a/C:evil", ".")) {
            assertThatThrownBy(() -> ExportZip.entryName(Path.of(bad))).as(bad).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void zipsKeepProgramsRunnableAndNeverReplaceAFile() throws Exception {
        Path folder = Files.createDirectories(temp.resolve("in/deck"));
        Files.writeString(folder.resolve("run.sh"), "#!/bin/sh\n");
        Files.writeString(folder.resolve("README.txt"), "hello\n");
        Path zip = temp.resolve("out.zip");

        ExportZip.zip(temp.resolve("in"), zip, path -> path.getFileName().toString().equals("run.sh"));

        try (FileSystem files = FileSystems.newFileSystem(URI.create("jar:" + zip.toUri()), Map.of("enablePosixFileAttributes", "true"))) {
            assertThat(Files.getPosixFilePermissions(files.getPath("/deck/run.sh"))).contains(PosixFilePermission.OWNER_EXECUTE,
                    PosixFilePermission.OTHERS_EXECUTE);
            assertThat(Files.getPosixFilePermissions(files.getPath("/deck/README.txt"))).doesNotContain(PosixFilePermission.OWNER_EXECUTE);
        }
        try (var zipFile = new java.util.zip.ZipFile(zip.toFile())) {
            assertThat(zipFile.stream().map(java.util.zip.ZipEntry::getName))
                    .allMatch(name -> !name.startsWith("/") && !name.contains("\\") && !name.contains(".."));
        }
        assertThatThrownBy(() -> ExportZip.zip(temp.resolve("in"), zip, path -> false)).hasMessageContaining("already there");
    }

    @Test
    void saysPlainlyWhenThisJavaCantMakeASelfContainedExport() throws Exception {
        Path bare = Files.createDirectories(temp.resolve("jre/bin"));
        assertThat(NativeTools.missing(bare.getParent())).hasValueSatisfying(why -> assertThat(why)
                .contains("needs a full JDK 21, with jlink and jpackage", "hasn't got jlink or jpackage"));
        Files.writeString(NativeTools.tool(bare.getParent(), "jlink"), "");
        assertThat(NativeTools.missing(bare.getParent())).hasValueSatisfying(why -> assertThat(why).endsWith("hasn't got jpackage."));
        Files.writeString(NativeTools.tool(bare.getParent(), "jpackage"), "");
        assertThat(NativeTools.missing(bare.getParent())).isEmpty();
    }

    @Test
    void namesTheZipFromTheAppDecksId() {
        assertThat(AppDeckExporter.suggestedName("disk-doctor", ExportKind.DESKTOP, Toolkit.SWING)).isEqualTo("disk-doctor-swing.zip");
        assertThat(AppDeckExporter.suggestedName("disk-doctor", ExportKind.WEB, Toolkit.SWING)).isEqualTo("disk-doctor-web.zip");
        assertThat(AppDeckExporter.suggestedName("disk-doctor", ExportKind.NATIVE, Toolkit.SWING))
                .startsWith("disk-doctor-swing-").endsWith(".zip");
        assertThat(DFramework.version()).isNotBlank();
    }

    @Test
    void findsTheAppDeckBesideTheRunnerOrWhereItsTold() throws Exception {
        assertThat(AppDeckFile.find(new String[] {"x.json"}, ExportPartsTest.class)).isEqualTo(Path.of("x.json"));
        String was = System.getProperty(AppDeckFile.PROPERTY);
        try {
            System.setProperty(AppDeckFile.PROPERTY, "/app/deck.json");
            assertThat(AppDeckFile.find(new String[0], ExportPartsTest.class)).isEqualTo(Path.of("/app/deck.json"));
        } finally {
            if (was == null) {
                System.clearProperty(AppDeckFile.PROPERTY);
            } else {
                System.setProperty(AppDeckFile.PROPERTY, was);
            }
        }
        assertThat(AppDeckFile.isCheck(new String[] {"--check"})).isTrue();
        assertThat(AppDeckFile.isCheck(new String[] {"deck.json"})).isFalse();
    }
}
