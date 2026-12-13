package com.dframework.core.icon;

import java.net.URL;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * DFramework's icons, by id: Erin's <b>Spectrum Jewels</b> (glossy, for the
 * Outlook bar and other large places) and the flat <b>Spectrum Collection</b>
 * (light and dark versions, for menus, buttons, toasts and dialogs). Original
 * artwork by Erin, Image 7 Synthetics.
 *
 * <p>Core uses no toolkit, so this hands out {@link URL}s, as
 * {@link com.dframework.core.plugin.Plugin#iconUrl()} does. The Swing and
 * JavaFX libraries turn them into their own icons and pick the double-size
 * file for HiDPI screens.
 *
 * <pre>{@code
 * URL dig = DIcons.jewel("dns-dig", 48).orElseThrow();
 * URL save = DIcons.spectrum("save", 16, darkTheme).orElseThrow();
 * URL red = DIcons.jewel("dns-dig", 48, IconColour.RUBY).orElseThrow();
 * }</pre>
 *
 * <p>Every icon comes in the four {@linkplain IconColour colours} as well as
 * its home colour. If one has no picture in the colour asked for, you get its
 * home colour rather than nothing.
 *
 * <p>It also holds the application's {@linkplain #iconSet() icon set}, which
 * the libraries and plugins follow, and tells listeners when it changes.
 */
public final class DIcons {

    /** Sizes, in pixels, of the bundled jewels. */
    public static final List<Integer> JEWEL_SIZES = List.of(48, 64, 96, 128);

    /** Sizes, in pixels, of the bundled flat icons, in each of light and dark. */
    public static final List<Integer> SPECTRUM_SIZES = List.of(16, 24, 32, 48, 64);

    /** The DFramework identities: each is both a jewel and a flat icon. */
    public static final Set<String> NAVIGATION_IDS = Set.of(
            "controls", "fields", "toasts", "table", "notes", "users", "theme", "app-manager", "dns-dig",
            "git-browser", "time-in-java", "about", "showcase", "tracker", "admin", "plugins", "dframework",
            "port-watch", "certificate-inspector", "d-server", "os-commander", "hacking-tools", "applet-builder",
            "settings", "backup", "log-call", "open-call", "my-calls", "time-sheet");

    /** Jewels for business plugins DFramework doesn't have yet. */
    public static final Set<String> BUSINESS_JEWEL_IDS = Set.of(
            "stock-control", "point-of-sale", "cash-book", "creditors", "debtors");

    /** Flat icons for actions: buttons, menus and toolbars. */
    public static final Set<String> ACTION_IDS = Set.of(
            "new", "open", "save", "edit", "delete", "copy", "paste", "search", "filter", "refresh", "settings",
            "run", "stop", "pause", "terminal", "command-palette", "lock", "unlock", "help", "export", "import",
            "window", "exit", "print", "history", "replay", "clear", "undo", "redo", "add", "remove", "close",
            "download", "upload", "link", "favourite", "sort", "expand", "collapse", "toggle");

    /** Flat icons for outcomes: toasts and dialogs. */
    public static final Set<String> STATUS_IDS = Set.of("success", "warning", "error", "info");

    /** Flat icons for other things. */
    public static final Set<String> UTILITY_IDS = Set.of(
            "network", "database", "services", "logs", "ai-explanation", "folder", "file", "system-info", "cpu",
            "memory", "disk", "graphics-card", "display", "processes", "packages", "user", "certificate", "key",
            "shield", "bug", "port");

    private static final List<Consumer<IconSet>> LISTENERS = new CopyOnWriteArrayList<>();
    private static volatile IconSet iconSet = IconSet.JEWELS;

    private DIcons() {
    }

    /** Every jewel id: the DFramework identities and the business examples. */
    public static Set<String> jewelIds() {
        return union(List.of(NAVIGATION_IDS, BUSINESS_JEWEL_IDS));
    }

    /** Every flat icon id. */
    public static Set<String> spectrumIds() {
        return union(List.of(NAVIGATION_IDS, ACTION_IDS, STATUS_IDS, UTILITY_IDS));
    }

    /**
     * The jewel {@code id} at {@code size} pixels, or the nearest bundled size
     * above it (the largest if {@code size} is bigger than any).
     */
    public static Optional<URL> jewel(String id, int size) {
        return jewel(id, size, IconColour.DEFAULT);
    }

    /** {@link #jewel(String, int)} in {@code colour}, or in its home colour if it has no such version. */
    public static Optional<URL> jewel(String id, int size, IconColour colour) {
        return find("jewels/" + fit(JEWEL_SIZES, size), id, colour);
    }

    /**
     * The flat icon {@code id} at {@code size} pixels (or the nearest bundled
     * size above it), drawn for a dark background if {@code dark}.
     */
    public static Optional<URL> spectrum(String id, int size, boolean dark) {
        return spectrum(id, size, dark, IconColour.DEFAULT);
    }

    /** {@link #spectrum(String, int, boolean)} in {@code colour}, or in its home colour if it has no such version. */
    public static Optional<URL> spectrum(String id, int size, boolean dark, IconColour colour) {
        return find("spectrum/" + (dark ? "dark" : "light") + "/" + fit(SPECTRUM_SIZES, size), id, colour);
    }

    /**
     * The icon for {@code id} in {@code set}: a jewel for {@link IconSet#JEWELS}
     * (or the flat icon, if there is no jewel of that id),
     * a flat icon for {@link IconSet#SPECTRUM}, and nothing for
     * {@link IconSet#CLASSIC}, whose pictures belong to each application.
     */
    public static Optional<URL> large(IconSet set, String id, int size, boolean dark) {
        return large(set, id, size, dark, IconColour.DEFAULT);
    }

    /** {@link #large(IconSet, String, int, boolean)} in {@code colour}. */
    public static Optional<URL> large(IconSet set, String id, int size, boolean dark, IconColour colour) {
        return switch (set) {
            // Not every icon has a jewel ("network" hasn't): use the flat one rather than nothing.
            case JEWELS -> jewel(id, size, colour).or(() -> spectrum(id, size, dark, colour));
            case SPECTRUM -> spectrum(id, size, dark, colour);
            case CLASSIC -> Optional.empty();
        };
    }

    /**
     * The flat icon for {@code id} in {@code set}, for menus, buttons and the
     * like: the same in {@link IconSet#JEWELS} and {@link IconSet#SPECTRUM},
     * and nothing in {@link IconSet#CLASSIC}.
     */
    public static Optional<URL> small(IconSet set, String id, int size, boolean dark) {
        return small(set, id, size, dark, IconColour.DEFAULT);
    }

    /** {@link #small(IconSet, String, int, boolean)} in {@code colour}. */
    public static Optional<URL> small(IconSet set, String id, int size, boolean dark, IconColour colour) {
        return set == IconSet.CLASSIC ? Optional.empty() : spectrum(id, size, dark, colour);
    }

    /**
     * The size, in pixels, Outlook bars draw item icons at in {@code set}: 48
     * for jewels, which Erin drew for 48 and up, and 32 otherwise.
     */
    public static int barIconSize(IconSet set) {
        return set == IconSet.JEWELS ? 48 : 32;
    }

    /** The application's icon set. {@link IconSet#JEWELS} until it is changed. */
    public static IconSet iconSet() {
        return iconSet;
    }

    /** Changes the icon set and tells the listeners, on the calling thread. */
    public static void setIconSet(IconSet set) {
        Objects.requireNonNull(set, "set");
        if (set == iconSet) {
            return;
        }
        iconSet = set;
        LISTENERS.forEach(listener -> listener.accept(set));
    }

    /** Called with the new set whenever {@link #setIconSet} changes it. */
    public static void addIconSetListener(Consumer<IconSet> listener) {
        LISTENERS.add(Objects.requireNonNull(listener, "listener"));
    }

    public static void removeIconSetListener(Consumer<IconSet> listener) {
        LISTENERS.remove(listener);
    }

    /** The picture of {@code id} in {@code folder}: in {@code colour}, or else in its home colour. */
    private static Optional<URL> find(String folder, String id, IconColour colour) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(colour, "colour");
        String path = "/com/dframework/core/icons/" + folder + "/" + id;
        URL coloured = DIcons.class.getResource(path + colour.suffix() + ".png");
        return Optional.ofNullable(coloured != null ? coloured : DIcons.class.getResource(path + ".png"));
    }

    /** The smallest of {@code sizes} at least {@code wanted}, or the largest. */
    static int fit(List<Integer> sizes, int wanted) {
        for (int size : sizes) {
            if (size >= wanted) {
                return size;
            }
        }
        return sizes.get(sizes.size() - 1);
    }

    private static Set<String> union(List<Set<String>> sets) {
        return sets.stream().flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
    }
}
