package com.dframework.office.verba;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.apache.fontbox.ttf.FontHeaders;
import org.apache.fontbox.ttf.OS2WindowsMetricsTable;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeCollection;
import org.apache.fontbox.util.autodetect.FontFileFinder;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;

/**
 * The fonts on this computer that can go into a PDF: TrueType ones, whose maker allows it. A font that isn't here is
 * replaced by one that takes up the same room if there is one, and a character that a font doesn't have comes from another.
 */
public final class Typefaces {

    /** A font's file, and which one in it. */
    private record Face(File file, int index, String name, String family, boolean bold, boolean italic, int weight, int width) {

        /** The lower the better: how far it is from an ordinary regular or bold. */
        int odd() {
            return Math.abs(weight - (bold ? 700 : 400)) + 100 * Math.abs(width - 5);
        }
    }

    private record Key(String font, boolean bold, boolean italic) {
    }

    /** Fonts made to be as wide as these, letter for letter, so that lines end where they did. */
    private static final Map<String, List<String>> SAME_ROOM = Map.of(
            "arial", List.of("Liberation Sans", "Arimo", "Helvetica"), "helvetica", List.of("Arial", "Liberation Sans", "Arimo"),
            "times new roman", List.of("Liberation Serif", "Tinos", "Times"), "times", List.of("Times New Roman", "Liberation Serif", "Tinos"),
            "courier new", List.of("Liberation Mono", "Cousine"), "courier", List.of("Courier New", "Liberation Mono", "Cousine"),
            "calibri", List.of("Carlito"), "cambria", List.of("Caladea"), "georgia", List.of("Gelasio"));
    private static final List<String> SANS = List.of("Liberation Sans", "Arial", "DejaVu Sans", "Noto Sans", "Helvetica");
    private static final List<String> SERIF = List.of("Liberation Serif", "Times New Roman", "DejaVu Serif", "Noto Serif");
    private static final List<String> MONO = List.of("Liberation Mono", "Courier New", "DejaVu Sans Mono", "Menlo");
    /** Those with the most characters, for one that a font hasn't got. */
    private static final List<String> WIDEST = List.of("Liberation Sans", "Arial", "DejaVu Sans", "Noto Sans", "Segoe UI", "Segoe UI Symbol",
            "Arial Unicode MS", "Droid Sans Fallback", "Microsoft YaHei", "MS Gothic", "Yu Gothic", "Malgun Gothic", "Noto Sans Symbols",
            "Noto Sans Symbols2", "Noto Sans Hebrew", "Noto Sans Thai", "FreeSans", "Apple Symbols");
    private static final String INSIDE = "Liberation Sans";

    private static Typefaces here;

    private final Map<String, List<Face>> installed = new HashMap<>();
    private final Map<Object, Optional<Typeface>> loaded = new HashMap<>();
    private final Map<Key, Typeface> first = new HashMap<>();

    private Typefaces() {
        new FontFileFinder().find().parallelStream().map(Typefaces::faces).flatMap(List::stream).toList()
                .forEach(face -> installed.computeIfAbsent(face.family().toLowerCase(Locale.ROOT), family -> new ArrayList<>()).add(face));
    }

    /** This computer's. They're looked for once, which takes a second or so: an application can ask as it starts, in the background. */
    public static synchronized Typefaces here() {
        if (here == null) {
            here = new Typefaces();
        }
        return here;
    }

    /** The families there are to choose from, in order. */
    public List<String> families() {
        return installed.values().stream().map(faces -> faces.getFirst().family()).filter(name -> !name.startsWith("."))
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    private static List<Face> faces(URI where) {
        List<Face> faces = new ArrayList<>();
        try {
            File file = new File(where);
            String name = file.getName().toLowerCase(Locale.ROOT);
            if (name.endsWith(".ttc")) {
                int[] index = {0};
                TrueTypeCollection.processAllFontHeaders(file, headers -> add(faces, file, index[0]++, headers));
            } else if (name.endsWith(".ttf") || name.endsWith(".otf")) {
                try (RandomAccessReadBufferedFile in = new RandomAccessReadBufferedFile(file)) {
                    add(faces, file, -1, new TTFParser().parseTableHeaders(in));
                }
            }
        } catch (IOException | RuntimeException e) {
            return faces;   // a font that can't be read is one that isn't there
        }
        return faces;
    }

    private static void add(List<Face> faces, File file, int index, FontHeaders headers) {
        OS2WindowsMetricsTable about = headers.getOS2Windows();
        if (headers.getError() != null || headers.isOpenTypePostScript() || headers.getName() == null || headers.getFontFamily() == null || about == null) {
            return;
        }
        int may = about.getFsType();
        boolean allowed = (may & 0xF) != OS2WindowsMetricsTable.FSTYPE_RESTRICTED
                && (may & (OS2WindowsMetricsTable.FSTYPE_NO_SUBSETTING | OS2WindowsMetricsTable.FSTYPE_BITMAP_ONLY)) == 0;
        if (allowed) {
            int style = headers.getHeaderMacStyle() == null ? 0 : headers.getHeaderMacStyle();
            boolean bold = (style & 1) != 0 || (about.getFsSelection() & 0x20) != 0;
            boolean italic = (style & 2) != 0 || (about.getFsSelection() & 1) != 0;
            faces.add(new Face(file, index, headers.getName(), headers.getFontFamily(), bold, italic, about.getWeightClass(), about.getWidthClass()));
        }
    }

    private static List<String> like(String family) {
        String name = family.toLowerCase(Locale.ROOT);
        if (name.contains("mono") || name.contains("courier") || name.contains("consol") || name.contains("code")) {
            return MONO;
        }
        boolean serif = !name.contains("sans") && (name.contains("serif") || name.contains("roman") || name.contains("times") || name.contains("garamond")
                || name.contains("georgia") || name.contains("palatino") || name.contains("book") || name.contains("cambria"));
        return serif ? SERIF : SANS;
    }

    /** What's used for a font, whatever is written in it. */
    public synchronized Typeface of(String font, boolean bold, boolean italic) {
        return first.computeIfAbsent(new Key(font, bold, italic), key -> {
            List<String> names = new ArrayList<>(List.of(font));
            names.addAll(SAME_ROOM.getOrDefault(font.toLowerCase(Locale.ROOT), List.of()));
            names.addAll(like(font));
            return names.stream().map(name -> load(name, bold, italic)).flatMap(Optional::stream).findFirst().orElseGet(() -> inside(bold, italic));
        });
    }

    Typeface of(Look look) {
        return of(look.font(), look.bold(), look.italic());
    }

    /** The one for a character that a look's own font hasn't got, or null if none has it. */
    synchronized Typeface other(Look look, int character) {
        for (String name : WIDEST) {
            Optional<Typeface> found = load(name, look.bold(), look.italic());
            if (found.isPresent() && found.get().has(character)) {
                return found.get();
            }
        }
        Typeface last = inside(look.bold(), look.italic());
        return last.has(character) ? last : null;
    }

    /** The best there is of a family. */
    private Optional<Typeface> load(String family, boolean bold, boolean italic) {
        Face face = installed.getOrDefault(family.toLowerCase(Locale.ROOT), List.of()).stream()
                .min(Comparator.comparingInt((Face each) -> (each.bold() == bold ? 0 : 2) + (each.italic() == italic ? 0 : 1))
                        .thenComparingInt(Face::odd).thenComparing(Face::file)).orElse(null);
        if (face == null) {
            return Optional.empty();
        }
        return loaded.computeIfAbsent(List.of(face, bold, italic), key -> {
            try {
                return Optional.of(new Typeface(face.file(), face.index(), face.name(), face.family(), bold && !face.bold(), italic && !face.italic()));
            } catch (IOException | RuntimeException e) {
                return Optional.empty();   // it's damaged, or has no Unicode. Another will do
            }
        });
    }

    /** The one that PDFBox brings, for a computer with no fonts at all, as many a container is. */
    private Typeface inside(boolean bold, boolean italic) {
        return loaded.computeIfAbsent(List.of(INSIDE, bold, italic), key -> {
            try {
                return Optional.of(new Typeface(null, -1, "LiberationSans", INSIDE, bold, italic));
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).orElseThrow();
    }
}
