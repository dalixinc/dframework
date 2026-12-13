package com.dframework.core.icon;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What's in each of Erin's icon packs, in her order, read from the
 * {@code manifest.json} that comes with it. For browsing the icons, as the
 * showcases' galleries do; to draw one you know, {@link DIcons} is enough.
 *
 * <pre>{@code
 * IconCatalogue.JEWELS.search("server");   // D Server
 * }</pre>
 */
public enum IconCatalogue {

    /** The glossy jewels. */
    JEWELS("Jewels", "jewels", DIcons.JEWEL_SIZES),

    /** The flat icons, each in a light and a dark version. */
    SPECTRUM("Flat icons", "spectrum", DIcons.SPECTRUM_SIZES);

    /** One icon: its id, its name in words, and the group Erin put it in. */
    public record Entry(String id, String label, String group) {
    }

    // The manifests are flat lists of objects with plain text values, so they need no JSON parser.
    private static final Pattern ICON = Pattern.compile("\\{[^{}]*\"id\"[^{}]*\\}");

    private final String displayName;
    private final String folder;
    private final List<Integer> sizes;
    private List<Entry> entries;

    IconCatalogue(String displayName, String folder, List<Integer> sizes) {
        this.displayName = displayName;
        this.folder = folder;
        this.sizes = sizes;
    }

    /** The sizes, in pixels, the pack is bundled at. */
    public List<Integer> sizes() {
        return sizes;
    }

    /** Every icon in the pack. Read the first time it's asked for. */
    public synchronized List<Entry> entries() {
        if (entries == null) {
            entries = read();
        }
        return entries;
    }

    /**
     * The icons whose id, name or group contains every word of {@code text},
     * ignoring case. Blank text finds them all.
     */
    public List<Entry> search(String text) {
        String[] words = text.toLowerCase(Locale.ROOT).strip().split("\\s+");
        return entries().stream().filter(entry -> {
            String all = (entry.id() + " " + entry.label() + " " + entry.group()).toLowerCase(Locale.ROOT);
            for (String word : words) {
                if (!all.contains(word)) {
                    return false;
                }
            }
            return true;
        }).toList();
    }

    /** The name to show in a menu, such as "Jewels". */
    @Override
    public String toString() {
        return displayName;
    }

    private List<Entry> read() {
        try (InputStream in = IconCatalogue.class.getResourceAsStream(
                "/com/dframework/core/icons/" + folder + "/manifest.json")) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String groupKey = this == JEWELS ? "category" : "group";
            return ICON.matcher(json).results().map(match -> match.group())
                    .map(icon -> new Entry(text(icon, "id"), text(icon, "label"), text(icon, groupKey)))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String text(String icon, String key) {
        Matcher value = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(icon);
        if (!value.find()) {
            throw new IllegalStateException("No " + key + " in " + icon);
        }
        return value.group(1);
    }
}
