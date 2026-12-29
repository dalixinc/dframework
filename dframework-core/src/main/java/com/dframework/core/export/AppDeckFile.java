package com.dframework.core.export;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.plugin.Plugin;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Finds the App Deck file an exported runner opens. The runners (DAppletRunner for Swing, FxAppletRunner for JavaFX)
 * use it, so both look in the same places, in this order:
 *
 * <ol>
 *   <li>the file given on the command line, as run.sh and run.bat give it;</li>
 *   <li>the system property {@value #PROPERTY}, as a native app image's launcher sets it;</li>
 *   <li>the one .json file in an {@code applets} folder beside the runner's jar, or beside its {@code lib} folder.</li>
 * </ol>
 */
public final class AppDeckFile {

    /** The first argument that asks a runner only to check its App Deck: {@code run.sh --check}. */
    public static final String CHECK = "--check";

    /** The system property a native launcher passes the App Deck's place in. */
    public static final String PROPERTY = "dframework.appdeck";

    /**
     * The folder beside an App Deck's file that holds the files its Cartridges are made from, such as the designs of
     * Cartridges built in Cartridge Builder. Export App Deck puts them there.
     */
    public static final String CARTRIDGES = "cartridges";

    /**
     * The system property naming the folder built Cartridges are read from, in place of
     * {@code ~/.dframework/cartridges}. A runner sets it to the {@value #CARTRIDGES} folder beside its App Deck, if
     * there's one, so an exported App Deck uses its own copies; the tests set it to a folder of their own.
     */
    public static final String CARTRIDGES_PROPERTY = "dframework.cartridges";

    private AppDeckFile() {
    }

    /**
     * @param args   the runner's command line
     * @param runner the runner's class, to look beside its jar
     * @throws IOException saying where it looked, if there's no file, or more than one to choose from
     */
    public static Path find(String[] args, Class<?> runner) throws IOException {
        if (args.length > 0) {
            return Path.of(args[0]);
        }
        String property = System.getProperty(PROPERTY);
        if (property != null && !property.isBlank()) {
            return Path.of(property);
        }
        List<Path> places = new ArrayList<>();
        try {
            Path jar = Path.of(runner.getProtectionDomain().getCodeSource().getLocation().toURI());
            places.add(jar.resolveSibling("applets"));
            if (jar.getParent() != null) {
                places.add(jar.getParent().resolveSibling("applets"));
            }
        } catch (URISyntaxException | RuntimeException noJar) {
            // Not from a jar: only the command line and the property can say.
        }
        for (Path place : places) {
            if (Files.isDirectory(place)) {
                List<Path> decks;
                try (Stream<Path> files = Files.list(place)) {
                    decks = files.filter(file -> file.getFileName().toString().endsWith(".json")).sorted().toList();
                }
                if (decks.size() == 1) {
                    return decks.get(0);
                }
                if (decks.size() > 1) {
                    throw new IOException("There's more than one App Deck in " + place + ". Say which, such as: run.sh "
                            + place.relativize(decks.get(0)));
                }
            }
        }
        throw new IOException("No App Deck file was given, and there isn't one in an applets folder beside this program.");
    }

    /**
     * The App Deck file an App Deck that's a program of its own ({@link OwnProgram}) was given: after {@code --applet} on
     * its command line, or in {@value #PROPERTY}, as an export starts it. Any built Cartridges beside it are used.
     *
     * @return the file, or empty for the one that comes with the program
     */
    public static Optional<Path> given(List<String> args) {
        int at = args.indexOf("--applet");
        String property = System.getProperty(PROPERTY, "");
        String file = at >= 0 && at + 1 < args.size() ? args.get(at + 1) : property;
        if (file.isBlank()) {
            return Optional.empty();
        }
        Path deck = Path.of(file);
        useCartridgesBeside(deck);
        return Optional.of(deck);
    }

    /**
     * What a runner does first, before it looks for its Cartridges: if its App Deck has a {@value #CARTRIDGES} folder
     * beside it, built Cartridges are read from there ({@value #CARTRIDGES_PROPERTY}), unless that's set already.
     * If the App Deck can't be found, nothing changes: opening or checking it says why.
     */
    public static void prepare(String[] args, Class<?> runner) {
        String[] deck = isCheck(args) ? Arrays.copyOfRange(args, 1, args.length) : args;
        try {
            useCartridgesBeside(find(deck, runner));
        } catch (IOException notFound) {
            // Said when it's opened.
        }
    }

    /** Reads built Cartridges from the {@value #CARTRIDGES} folder beside {@code deck}, if there's one and nothing else is set. */
    public static void useCartridgesBeside(Path deck) {
        String set = System.getProperty(CARTRIDGES_PROPERTY);
        Path beside = deck.toAbsolutePath().resolveSibling(CARTRIDGES);
        if ((set == null || set.isBlank()) && Files.isDirectory(beside)) {
            System.setProperty(CARTRIDGES_PROPERTY, beside.toString());
        }
    }

    /** Whether a runner's command line asks only to check: {@code --check}, perhaps followed by the file. */
    public static boolean isCheck(String[] args) {
        return args.length > 0 && args[0].equals(CHECK);
    }

    /**
     * What a runner does for {@code --check}: reads the App Deck, and says whether each Cartridge on its bar is
     * here, without opening a window. Someone given an export can run it to see it's whole; the tests do.
     *
     * @param plugins the Cartridges the runner found, with ServiceLoader as it would when opening the App Deck
     * @return the exit code: 0 if the App Deck can be read and every Cartridge is here
     */
    public static int check(String[] args, Class<?> runner, List<? extends Plugin> plugins, PrintStream out) {
        try {
            AppletConfig config = AppletReader.read(find(Arrays.copyOfRange(args, 1, args.length), runner));
            out.println("App Deck: " + config.name());
            int missing = 0;
            for (AppletConfig.Item item : config.items()) {
                boolean here = plugins.stream().anyMatch(plugin -> plugin.id().equals(item.plugin()));
                out.println((here ? "  found:   " : "  MISSING: ") + item.plugin());
                missing += here ? 0 : 1;
            }
            out.println(missing == 0 ? "Every Cartridge it uses is here." : missing + " missing.");
            return missing == 0 ? 0 : 1;
        } catch (AppletException | IOException e) {
            out.println(e.getMessage());
            return 1;
        }
    }
}
