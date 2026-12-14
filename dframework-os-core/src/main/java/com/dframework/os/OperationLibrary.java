package com.dframework.os;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Every operation OS Commander knows: the ones bundled with it, then the
 * user's own, from {@code .json} files in {@link OsInfo#operationsFolder}. One of the
 * user's with the same id as a bundled one replaces it. A file that's broken is
 * reported in {@link #problems()} and the rest carry on.
 */
public final class OperationLibrary {

    /** The order to offer categories in; any others come after, as found. */
    private static final List<String> CATEGORIES = List.of("Installed apps", "Processes", "Services",
            "Network and ports", "Disks", "Logs", "Users", "Packages", "Hardware");

    private static final String BUNDLED = "operations/";

    private final List<Operation> operations;
    private final List<String> problems;

    private OperationLibrary(List<Operation> operations, List<String> problems) {
        this.operations = List.copyOf(operations);
        this.problems = List.copyOf(problems);
    }

    /** Reads everything afresh. Reads files, so call it off the user-interface thread. */
    public static OperationLibrary load(Path userFolder) {
        Map<String, Operation> all = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        for (String name : bundled()) {
            add(OperationReader.read(name, resource(name), id -> Operation.Origin.BUNDLED), all, problems);
        }
        Map<String, String> bundled = new LinkedHashMap<>();
        all.forEach((id, operation) -> bundled.put(id, operation.title()));
        Map<String, String> whose = new LinkedHashMap<>();
        for (Path file : files(userFolder, problems)) {
            String name = file.getFileName().toString();
            try {
                OperationReader read = OperationReader.read(name, Files.readString(file),
                        id -> new Operation.Origin(name, bundled.getOrDefault(id, "")));
                problems.addAll(read.problems());
                for (Operation operation : read.operations()) {
                    String first = whose.putIfAbsent(operation.id(), name);
                    if (first != null) {
                        problems.add(name + ": " + operation.id() + ": " + first + " already has one with this id");
                    } else {
                        all.put(operation.id(), operation);   // in place of a bundled one, if there is one
                    }
                }
            } catch (CharacterCodingException e) {
                problems.add(name + ": it isn't saved as UTF-8 text");
            } catch (IOException e) {
                problems.add(name + ": it couldn't be read (" + e.getMessage() + ")");
            }
        }
        return new OperationLibrary(List.copyOf(all.values()), problems);
    }

    private static void add(OperationReader read, Map<String, Operation> all, List<String> problems) {
        problems.addAll(read.problems());
        for (Operation operation : read.operations()) {
            if (all.putIfAbsent(operation.id(), operation) != null) {
                problems.add("Two bundled operations are called " + operation.id());
            }
        }
    }

    private static List<Path> files(Path folder, List<String> problems) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".json")).sorted().toList();
        } catch (IOException e) {
            problems.add(folder + " couldn't be read (" + e.getMessage() + ")");
            return List.of();
        }
    }

    /** The bundled files, as listed in {@code files.txt}: a jar's folders can't be listed reliably. */
    static List<String> bundled() {
        return resource("files.txt").lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
    }

    private static String resource(String name) {
        try (InputStream in = OperationLibrary.class.getResourceAsStream(BUNDLED + name)) {
            if (in == null) {
                throw new IllegalStateException("OS Commander's own file " + name + " is missing");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Only those in these categories or with these ids, as if the rest didn't exist: nothing can run one, not even
     * the history. A name that's neither is one of the {@link #problems()}.
     *
     * @param names in small letters, as {@link OsSettings#allow} gives them
     */
    public OperationLibrary only(Set<String> names) {
        Set<String> unknown = new LinkedHashSet<>(names);
        List<Operation> kept = new ArrayList<>();
        for (Operation operation : operations) {
            String category = operation.category().strip().toLowerCase(Locale.ROOT);
            unknown.remove(category);
            unknown.remove(operation.id());
            if (names.contains(category) || names.contains(operation.id())) {
                kept.add(operation);
            }
        }
        List<String> all = new ArrayList<>(problems);
        unknown.forEach(name -> all.add("This application's own file allows \"" + name + "\", which isn't a category or an operation"));
        return new OperationLibrary(kept, all);
    }

    /** What {@link #load} gives, less whatever {@code settings} doesn't allow. */
    public static OperationLibrary load(Path userFolder, OsSettings settings) {
        OperationLibrary library = load(userFolder);
        return settings.allow().map(library::only).orElse(library);
    }

    /** All of them, whatever system they're for. */
    public List<Operation> operations() {
        return operations;
    }

    /** What was wrong with the files, in plain words; empty if nothing was. */
    public List<String> problems() {
        return problems;
    }

    public Optional<Operation> find(String id) {
        return operations.stream().filter(operation -> operation.id().equals(id)).findFirst();
    }

    /**
     * The operations to offer on {@code os}, by category in the order to show
     * them. One that can't run here for want of a program is included, for
     * {@link Commander#readiness} to say why; those for other systems aren't.
     */
    public Map<String, List<Operation>> byCategory(OperatingSystem os) {
        Set<String> names = new LinkedHashSet<>(CATEGORIES);
        List<Operation> here = operations.stream().filter(operation -> operation.os().contains(os.family())
                && (operation.distributions().isEmpty() || operation.distributions().stream().anyMatch(os::isLike))).toList();
        here.forEach(operation -> names.add(operation.category()));
        Map<String, List<Operation>> byCategory = new LinkedHashMap<>();
        for (String name : names) {
            List<Operation> in = here.stream().filter(operation -> operation.category().equals(name)).toList();
            if (!in.isEmpty()) {
                byCategory.put(name, in);
            }
        }
        return byCategory;
    }
}
