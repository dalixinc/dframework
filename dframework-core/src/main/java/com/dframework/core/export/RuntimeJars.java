package com.dframework.core.export;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;

/**
 * What's on this program's runtime path, jar by jar, and which of them a Cartridge needs.
 *
 * <p>Each entry on the class path or module path is a jar (from a release download, in {@code lib/}) or a folder of
 * classes (from a Gradle build: {@code build/classes/java/main}, with its {@code build/resources/main} beside it).
 * A {@link Unit} is one of each: a jar, or a module's two folders, which an export turns into a jar of the same name
 * the module's own jar would have.
 *
 * <p>{@link #needs} follows what a unit uses until there's nothing more: every package its classes name (read from
 * the class files, see {@link ClassReferences}), and every module its module-info requires. The JDK's own modules
 * are noted rather than included, for jlink to use.
 */
public final class RuntimeJars {

    /** One jar, or one module's folders, on the runtime path. */
    public static final class Unit {

        private final String name;
        private final List<Path> paths;
        private final Set<String> packages;
        private final Optional<ModuleDescriptor> descriptor;
        private final Optional<String> automaticModule;
        private Set<String> used;

        private Unit(String name, List<Path> paths, Set<String> packages, Optional<ModuleDescriptor> descriptor,
                Optional<String> automaticModule) {
            this.name = name;
            this.paths = List.copyOf(paths);
            this.packages = Set.copyOf(packages);
            this.descriptor = descriptor;
            this.automaticModule = descriptor.isPresent() ? Optional.empty() : automaticModule;
        }

        /** Its jar's name in an export, such as dframework-os-4.3.0.jar. */
        public String name() {
            return name;
        }

        /** Where it is: one jar, or a classes folder and perhaps a resources folder. */
        public List<Path> paths() {
            return paths;
        }

        /** Whether it's folders, which an export turns into a jar. */
        public boolean isFolder() {
            return Files.isDirectory(paths.get(0));
        }

        /** Whether it's the tests of the Gradle module that's running them, which no export has. */
        boolean isTests() {
            return paths.get(0).endsWith(Path.of("build", "classes", "java", "test"))
                    || paths.get(0).endsWith(Path.of("build", "resources", "test"));
        }

        /** The packages its classes are in. */
        public Set<String> packages() {
            return packages;
        }

        /**
         * Its module's name: from its module-info, or, for a jar without one, the automatic module name Java gives
         * it on the module path (see {@link RuntimeJars#automaticModuleName}).
         */
        public Optional<String> module() {
            return descriptor.map(ModuleDescriptor::name).or(() -> automaticModule);
        }

        Optional<ModuleDescriptor> descriptor() {
            return descriptor;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /** What a set of units needs: the units, in the order they were found, and the JDK's modules they use. */
    public record Needs(List<Unit> units, Set<String> jdkModules) {

        public Needs {
            units = List.copyOf(units);
            jdkModules = Collections.unmodifiableSortedSet(new TreeSet<>(jdkModules));
        }
    }

    private final List<Unit> units;
    private final Map<String, List<Unit>> byPackage = new HashMap<>();
    private final Map<String, Unit> byModule = new HashMap<>();
    /** Every package in the JDK this is running on, and the module it's in. */
    private final Map<String, String> jdkPackages = new HashMap<>();

    private RuntimeJars(List<Unit> units) {
        this.units = List.copyOf(units);
        for (Unit unit : units) {
            for (String pkg : unit.packages) {
                byPackage.computeIfAbsent(pkg, p -> new ArrayList<>()).add(unit);
            }
            unit.descriptor.ifPresent(d -> byModule.putIfAbsent(d.name(), unit));
        }
        // Automatic modules after real ones, so a jar's derived name never takes the place of a real module's.
        for (Unit unit : units) {
            unit.automaticModule.ifPresent(module -> byModule.putIfAbsent(module, unit));
        }
        for (ModuleReference module : ModuleFinder.ofSystem().findAll()) {
            for (String pkg : module.descriptor().packages()) {
                jdkPackages.put(pkg, module.descriptor().name());
            }
        }
    }

    /** What this program was started with: its class path and module path. */
    public static RuntimeJars ofThisProgram(String version) throws IOException {
        List<Path> entries = new ArrayList<>();
        for (String property : List.of("jdk.module.path", "java.class.path")) {
            entries.addAll(entries(System.getProperty(property, "")));
        }
        return of(entries, version);
    }

    /** What a class path names. */
    static List<Path> entries(String classPath) {
        return Arrays.stream(classPath.split(File.pathSeparator)).filter(entry -> !entry.isEmpty())
                .map(entry -> Path.of(entry).toAbsolutePath().normalize()).toList();
    }

    /** The jar or folder on a class path that has a class, by its full name, without reading the rest. */
    static Optional<Path> withClass(String classPath, String type) {
        String file = type.replace('.', '/') + ".class";
        return entries(classPath).stream().filter(entry -> has(entry, file)).findFirst();
    }

    /** The text of the first file with this name in any of the units, whichever package it's in. */
    Optional<String> text(String name) throws IOException {
        for (Unit unit : units) {
            for (Path path : unit.paths) {
                if (Files.isDirectory(path)) {
                    try (Stream<Path> files = Files.walk(path)) {
                        Optional<Path> found = files.filter(file -> file.endsWith(name)).findFirst();
                        if (found.isPresent()) {
                            return Optional.of(Files.readString(found.get()));
                        }
                    }
                    continue;
                }
                try (JarFile jar = new JarFile(path.toFile())) {
                    Optional<JarEntry> found = jar.stream().filter(entry -> entry.getName().endsWith("/" + name)).findFirst();
                    if (found.isPresent()) {
                        return Optional.of(new String(jar.getInputStream(found.get()).readAllBytes(), StandardCharsets.UTF_8));
                    }
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The units these entries make. A Gradle resources folder goes with its classes folder; entries that are
     * missing, or are neither jar nor folder, are left out.
     *
     * @param version for naming a jar made from folders
     */
    public static RuntimeJars of(List<Path> entries, String version) throws IOException {
        Map<Path, List<Path>> folders = new LinkedHashMap<>();
        List<Unit> units = new ArrayList<>();
        Set<Path> seen = new HashSet<>();
        for (Path entry : entries) {
            if (!seen.add(entry) || !Files.exists(entry)) {
                continue;
            }
            if (Files.isDirectory(entry) && isFolderOfJars(entry)) {
                // A module path can name a folder of jars, such as lib: each jar in it is on the path.
                List<Path> jars;
                try (Stream<Path> files = Files.list(entry)) {
                    jars = files.filter(file -> file.getFileName().toString().endsWith(".jar")).sorted().toList();
                }
                for (Path jar : jars) {
                    if (seen.add(jar)) {
                        units.add(jarUnit(jar));
                    }
                }
            } else if (Files.isDirectory(entry)) {
                folders.computeIfAbsent(projectOf(entry).orElse(entry), p -> new ArrayList<>()).add(entry);
            } else if (entry.getFileName().toString().endsWith(".jar")) {
                units.add(jarUnit(entry));
            }
        }
        for (Map.Entry<Path, List<Path>> project : folders.entrySet()) {
            List<Path> paths = new ArrayList<>(project.getValue());
            // The classes first, and the resources folder too even if it wasn't on the path itself.
            paths.sort((a, b) -> Boolean.compare(!a.toString().contains("classes"), !b.toString().contains("classes")));
            Path resources = project.getKey().resolve("build").resolve("resources").resolve("main");
            if (projectOf(paths.get(0)).isPresent() && Files.isDirectory(resources) && !paths.contains(resources)) {
                paths.add(resources);
            }
            String name = projectOf(paths.get(0)).map(p -> p.getFileName() + "-" + version + ".jar")
                    .orElse(paths.get(0).getFileName() + ".jar");
            units.add(folderUnit(name, paths));
        }
        return new RuntimeJars(units);
    }

    /** A folder that holds jars rather than classes: not a Gradle build folder, and no module-info.class in it. */
    private static boolean isFolderOfJars(Path folder) throws IOException {
        if (projectOf(folder).isPresent() || Files.exists(folder.resolve("module-info.class"))) {
            return false;
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.anyMatch(file -> file.getFileName().toString().endsWith(".jar"));
        }
    }

    /** The Gradle project a build folder belongs to: P for P/build/classes/java/main or P/build/resources/main. */
    static Optional<Path> projectOf(Path folder) {
        Path build = null;
        if (folder.getNameCount() >= 4 && folder.endsWith(Path.of("build", "classes", "java", "main"))) {
            build = folder.getParent().getParent().getParent();
        } else if (folder.getNameCount() >= 3 && folder.endsWith(Path.of("build", "resources", "main"))) {
            build = folder.getParent().getParent();
        }
        return build == null || build.getParent() == null ? Optional.empty() : Optional.of(build.getParent());
    }

    public List<Unit> units() {
        return units;
    }

    /** The unit a path is part of, such as the jar a plugin's class came from. */
    public Optional<Unit> unitAt(Path path) {
        Path normal = path.toAbsolutePath().normalize();
        return units.stream().filter(unit -> unit.paths.contains(normal)).findFirst();
    }

    /** The unit with a class in {@code pkg}. */
    public Optional<Unit> holding(String pkg) {
        return byPackage.getOrDefault(pkg, List.of()).stream().findFirst();
    }

    /** The unit that has a class, by its full name. */
    public Optional<Unit> withClass(String type) {
        String file = type.replace('.', '/') + ".class";
        return byPackage.getOrDefault(type.substring(0, type.lastIndexOf('.')), List.of()).stream()
                .filter(unit -> unit.paths.stream().anyMatch(path -> has(path, file))).findFirst();
    }

    private static boolean has(Path path, String file) {
        if (Files.isDirectory(path)) {
            return Files.isRegularFile(path.resolve(file));
        }
        try (JarFile jar = new JarFile(path.toFile())) {
            return jar.getJarEntry(file) != null;
        } catch (IOException unreadable) {
            return false;   // it was read a moment ago
        }
    }

    /**
     * {@code start}, and everything it needs, until there's nothing more.
     *
     * @param leaveOut units never to include, even if something uses them
     * @throws ExportException if a module something requires isn't here, or a DFramework package something uses
     */
    public Needs needs(Collection<Unit> start, Collection<Unit> leaveOut) throws ExportException {
        Set<Unit> found = new LinkedHashSet<>();
        Set<String> jdk = new TreeSet<>();
        Deque<Unit> toDo = new ArrayDeque<>(start);
        while (!toDo.isEmpty()) {
            Unit unit = toDo.removeFirst();
            if (leaveOut.contains(unit) || !found.add(unit)) {
                continue;
            }
            for (String pkg : used(unit)) {
                List<Unit> holders = byPackage.get(pkg);
                if (holders != null) {
                    holders.forEach(toDo::addLast);
                } else if (jdkPackages.containsKey(pkg)) {
                    jdk.add(jdkPackages.get(pkg));
                } else if (pkg.startsWith("com.dframework.")) {
                    // A library can mention a package it only uses if it's there; DFramework's own code can't.
                    throw new ExportException(unit.name + " uses " + pkg + ", which isn't in any jar here.");
                }
            }
            // Service binding, as Java does it, for the JDK's own services only, such as java.sql.Driver: a unit
            // that uses one brings every unit here that provides it. A JDBC driver is found only through its
            // service file, and may not be a module at all (MySQL's isn't), so nothing else would name it.
            // DFramework's own services (Cartridges, the assistant) aren't bound: those are chosen one by one.
            for (String service : unit.descriptor.map(ModuleDescriptor::uses).orElse(Set.of())) {
                int dot = service.lastIndexOf('.');
                if (dot < 0 || !jdkPackages.containsKey(service.substring(0, dot))) {
                    continue;
                }
                for (Unit other : units) {
                    try {
                        if (!found.contains(other) && !providers(other, service).isEmpty()) {
                            toDo.addLast(other);
                        }
                    } catch (IOException e) {
                        throw new ExportException(other.name + " couldn't be read: " + e.getMessage(), e);
                    }
                }
            }
            for (ModuleDescriptor.Requires requires : unit.descriptor.map(ModuleDescriptor::requires).orElse(Set.of())) {
                Unit module = byModule.get(requires.name());
                boolean optional = requires.modifiers().contains(ModuleDescriptor.Requires.Modifier.STATIC);
                if (module != null) {
                    toDo.addLast(module);
                } else if (ModuleFinder.ofSystem().find(requires.name()).isPresent()) {
                    jdk.add(requires.name());
                } else if (!optional) {
                    throw new ExportException(unit.name + " needs the module " + requires.name() + ", which isn't here.");
                }
            }
        }
        return new Needs(new ArrayList<>(found), jdk);
    }

    /**
     * Puts {@code unit} in {@code folder} as a jar: copied if it is one, made from its folders if not.
     *
     * @return the jar
     */
    public static Path writeJar(Unit unit, Path folder) throws IOException {
        Path jar = folder.resolve(unit.name);
        if (!unit.isFolder()) {
            Files.copy(unit.paths.get(0), jar);
            return jar;
        }
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        Set<String> written = new HashSet<>();
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream zip = new JarOutputStream(out, manifest)) {
            written.add(JarFile.MANIFEST_NAME);
            for (Path root : unit.paths) {
                List<Path> files;
                try (Stream<Path> walk = Files.walk(root)) {
                    files = walk.filter(Files::isRegularFile).sorted().toList();
                }
                for (Path file : files) {
                    String name = ExportZip.entryName(root.relativize(file));
                    if (!written.add(name)) {
                        continue;   // the same file in both folders: the classes folder's wins
                    }
                    zip.putNextEntry(new JarEntry(name));
                    Files.copy(file, zip);
                    zip.closeEntry();
                }
            }
        }
        return jar;
    }

    /**
     * The units that provide one of the JDK's own services, such as an XML reader. A library asks Java for the service, so
     * no class names the unit, and {@link #needs} follows only what's named.
     */
    List<Unit> jdkProviders() throws ExportException {
        List<Unit> found = new ArrayList<>();
        for (Unit unit : units) {
            try {
                if (services(unit).stream().anyMatch(service -> service.contains(".")
                        && jdkPackages.containsKey(service.substring(0, service.lastIndexOf('.'))))) {
                    found.add(unit);
                }
            } catch (IOException e) {
                throw new ExportException(unit.name + " couldn't be read: " + e.getMessage(), e);
            }
        }
        return found;
    }

    /** Every service a unit has a service file for, or provides in its module-info. */
    private static Set<String> services(Unit unit) throws IOException {
        Set<String> services = new HashSet<>();
        unit.descriptor.ifPresent(d -> d.provides().forEach(p -> services.add(p.service())));
        String folder = "META-INF/services/";
        for (Path path : unit.paths) {
            if (Files.isDirectory(path)) {
                if (Files.isDirectory(path.resolve(folder))) {
                    try (Stream<Path> files = Files.list(path.resolve(folder))) {
                        files.forEach(file -> services.add(file.getFileName().toString()));
                    }
                }
                continue;
            }
            try (JarFile jar = new JarFile(path.toFile())) {
                jar.stream().map(JarEntry::getName).filter(name -> name.startsWith(folder) && !name.endsWith("/"))
                        .forEach(name -> services.add(name.substring(folder.length())));
            }
        }
        return services;
    }

    /** The packages {@code unit}'s classes use, read once. */
    private static Set<String> used(Unit unit) throws ExportException {
        if (unit.used == null) {
            Set<String> used = new HashSet<>();
            try {
                forEachClass(unit.paths, (name, bytes) -> used.addAll(ClassReferences.packagesUsed(bytes)));
            } catch (IOException e) {
                throw new ExportException(unit.name + " couldn't be read: " + e.getMessage(), e);
            }
            unit.used = used;
        }
        return unit.used;
    }

    private static Unit jarUnit(Path jar) throws IOException {
        Set<String> packages = new HashSet<>();
        forEachClass(List.of(jar), (name, bytes) -> addPackage(packages, name));
        Optional<ModuleDescriptor> descriptor = Optional.empty();
        Optional<String> automatic;
        // Opened for this Java's version, so a multi-release jar's META-INF/versions/9/module-info.class counts.
        try (JarFile file = new JarFile(jar.toFile(), true, java.util.zip.ZipFile.OPEN_READ, JarFile.runtimeVersion())) {
            JarEntry info = file.getJarEntry("module-info.class");
            if (info != null) {
                try (InputStream in = file.getInputStream(info)) {
                    descriptor = Optional.of(ModuleDescriptor.read(in));
                }
            }
            automatic = automaticModuleName(jar.getFileName().toString(), file.getManifest());
        }
        return new Unit(jar.getFileName().toString(), List.of(jar), packages, descriptor, automatic);
    }

    /**
     * The name Java gives a jar without a module-info when it's on the module path: its manifest's
     * {@code Automatic-Module-Name}, or else one made from the file name, as {@code ModuleFinder} makes it. The
     * {@code .jar} and a trailing version (such as {@code -2.15.1}) are dropped, each run of characters that aren't
     * letters or digits becomes a dot, and dots at either end go. So {@code joda-time-2.15.1.jar} without its
     * manifest's name would be {@code joda.time}.
     *
     * @param fileName the jar's file name
     * @param manifest its manifest, or null
     * @return the name, or empty if none can be made
     */
    public static Optional<String> automaticModuleName(String fileName, Manifest manifest) {
        if (manifest != null) {
            String named = manifest.getMainAttributes().getValue("Automatic-Module-Name");
            if (named != null && !named.isBlank()) {
                return Optional.of(named.strip());
            }
        }
        String name = fileName.endsWith(".jar") ? fileName.substring(0, fileName.length() - 4) : fileName;
        java.util.regex.Matcher version = java.util.regex.Pattern.compile("-(\\d+(\\.|$))").matcher(name);
        if (version.find()) {
            name = name.substring(0, version.start());
        }
        name = name.replaceAll("[^A-Za-z0-9]+", ".").replaceAll("^\\.+|\\.+$", "");
        return name.isEmpty() ? Optional.empty() : Optional.of(name);
    }

    private static Unit folderUnit(String name, List<Path> folders) throws IOException {
        Set<String> packages = new HashSet<>();
        forEachClass(folders, (file, bytes) -> addPackage(packages, file));
        Optional<ModuleDescriptor> descriptor = Optional.empty();
        Path info = folders.get(0).resolve("module-info.class");
        if (Files.isRegularFile(info)) {
            try (InputStream in = Files.newInputStream(info)) {
                descriptor = Optional.of(ModuleDescriptor.read(in));
            }
        }
        return new Unit(name, folders, packages, descriptor, Optional.empty());
    }

    private interface ClassVisitor {
        void visit(String name, byte[] bytes) throws IOException;
    }

    /**
     * Calls {@code visitor} with each class file's name (with slashes, from the top of the jar or folder) and its
     * bytes. A multi-release jar's versioned classes count as the same names. module-info is left out.
     */
    private static void forEachClass(List<Path> paths, ClassVisitor visitor) throws IOException {
        for (Path path : paths) {
            if (Files.isDirectory(path)) {
                List<Path> files;
                try (Stream<Path> walk = Files.walk(path)) {
                    files = walk.filter(file -> file.toString().endsWith(".class")).toList();
                }
                for (Path file : files) {
                    String name = ExportZip.entryName(path.relativize(file));
                    if (!name.endsWith("module-info.class")) {
                        visitor.visit(name, Files.readAllBytes(file));
                    }
                }
            } else {
                try (JarFile jar = new JarFile(path.toFile())) {
                    for (JarEntry entry : jar.stream().toList()) {
                        String name = withoutVersion(entry.getName());
                        if (name.endsWith(".class") && !name.endsWith("module-info.class")) {
                            try (InputStream in = jar.getInputStream(entry)) {
                                visitor.visit(name, in.readAllBytes());
                            }
                        }
                    }
                } catch (UncheckedIOException e) {
                    throw e.getCause();
                }
            }
        }
    }

    /** META-INF/versions/17/a/B.class is a/B.class. */
    private static String withoutVersion(String name) {
        if (name.startsWith("META-INF/versions/")) {
            int slash = name.indexOf('/', "META-INF/versions/".length());
            return slash < 0 ? name : name.substring(slash + 1);
        }
        return name;
    }

    private static void addPackage(Set<String> packages, String classFile) {
        int slash = classFile.lastIndexOf('/');
        if (slash > 0 && !classFile.startsWith("META-INF/")) {
            packages.add(classFile.substring(0, slash).replace('/', '.'));
        }
    }

    /** The provider classes {@code unit} names for {@code service}, from its service file and its module-info. */
    static List<String> providers(Unit unit, String service) throws IOException {
        Set<String> providers = new LinkedHashSet<>();
        unit.descriptor.ifPresent(d -> d.provides().stream().filter(p -> p.service().equals(service))
                .forEach(p -> providers.addAll(p.providers())));
        String file = "META-INF/services/" + service;
        for (Path path : unit.paths) {
            String text = null;
            if (Files.isDirectory(path)) {
                Path services = path.resolve(file);
                if (Files.isRegularFile(services)) {
                    text = Files.readString(services, StandardCharsets.UTF_8);
                }
            } else {
                try (JarFile jar = new JarFile(path.toFile())) {
                    JarEntry entry = jar.getJarEntry(file);
                    if (entry != null) {
                        try (InputStream in = jar.getInputStream(entry)) {
                            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        }
                    }
                }
            }
            if (text != null) {
                text.lines().map(line -> line.replaceAll("#.*", "").strip()).filter(line -> !line.isEmpty())
                        .forEach(providers::add);
            }
        }
        return new ArrayList<>(providers);
    }
}
