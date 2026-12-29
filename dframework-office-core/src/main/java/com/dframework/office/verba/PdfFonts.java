package com.dframework.office.verba;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.apache.fontbox.ttf.CmapLookup;
import org.apache.fontbox.ttf.FontHeaders;
import org.apache.fontbox.ttf.HorizontalHeaderTable;
import org.apache.fontbox.ttf.OS2WindowsMetricsTable;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeCollection;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.fontbox.util.autodetect.FontFileFinder;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/**
 * The fonts that go into one PDF. A font that this computer doesn't have, or whose maker doesn't let it be put in a file, is
 * replaced by one that takes up the same room if there is one. A character that a font doesn't have comes from another.
 */
final class PdfFonts implements AutoCloseable {

    /** A font's file, and which one in it. */
    private record Face(File file, String name, boolean collection, String family, boolean bold, boolean italic, int weight, int width) {

        /** The lower the better: how far it is from an ordinary regular or bold. */
        int odd() {
            return Math.abs(weight - (bold ? 700 : 400)) + 100 * Math.abs(width - 5);
        }
    }

    /** A font that's in the PDF, or will be. */
    static final class Used {
        final PDType0Font font;
        /** For a size of 1. */
        final double ascent;
        final double descent;
        final double gap;
        /** Whether the font has no bold or italic of its own, so that it has to be drawn that way. */
        final boolean thicken;
        final boolean lean;
        private final CmapLookup glyphs;
        private final TrueTypeFont file;
        private final double units;
        private final Map<Integer, Double> widths = new HashMap<>();

        private Used(PDDocument pdf, TrueTypeFont file, boolean thicken, boolean lean) throws IOException {
            this.file = file;
            file.setEnableGsub(false);   // it would change some letters' widths after they've been measured
            this.font = PDType0Font.load(pdf, file, true);
            this.glyphs = file.getUnicodeCmapLookup();
            this.units = file.getUnitsPerEm();
            HorizontalHeaderTable header = file.getHorizontalHeader();
            this.ascent = header.getAscender() / units;
            this.descent = -header.getDescender() / units;
            this.gap = Math.max(0, header.getLineGap() / units);
            this.thicken = thicken;
            this.lean = lean;
        }

        boolean has(int character) {
            return glyphs.getGlyphId(character) > 0;
        }

        /** How wide a character is, for a size of 1. */
        double width(int character) {
            return widths.computeIfAbsent(character, each -> {
                try {
                    return file.getAdvanceWidth(glyphs.getGlyphId(each)) / units;
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            });
        }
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
    private static final String INSIDE = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";

    private static Map<String, List<Face>> installed;

    private final PDDocument pdf;
    private final List<AutoCloseable> open = new ArrayList<>();
    private final Map<String, Used> used = new LinkedHashMap<>();
    /** Which font a look's characters come from first. */
    private final Map<String, Used> chosen = new HashMap<>();
    private final Map<String, String> replaced = new TreeMap<>();
    private final Set<String> missing = new TreeSet<>();

    PdfFonts(PDDocument pdf) {
        this.pdf = pdf;
    }

    /** Every font here that can go into a PDF, by its family's name. Looked for once, which takes a second or so. */
    private static synchronized Map<String, List<Face>> installed() {
        if (installed == null) {
            Map<String, List<Face>> all = new HashMap<>();
            new FontFileFinder().find().parallelStream().map(PdfFonts::faces).flatMap(List::stream).toList()
                    .forEach(face -> all.computeIfAbsent(face.family().toLowerCase(Locale.ROOT), family -> new ArrayList<>()).add(face));
            installed = all;
        }
        return installed;
    }

    private static List<Face> faces(URI where) {
        List<Face> faces = new ArrayList<>();
        try {
            File file = new File(where);
            String name = file.getName().toLowerCase(Locale.ROOT);
            if (name.endsWith(".ttc")) {
                TrueTypeCollection.processAllFontHeaders(file, headers -> add(faces, file, true, headers));
            } else if (name.endsWith(".ttf") || name.endsWith(".otf")) {
                try (RandomAccessReadBufferedFile in = new RandomAccessReadBufferedFile(file)) {
                    add(faces, file, false, new TTFParser().parseTableHeaders(in));
                }
            }
        } catch (IOException | RuntimeException e) {
            return faces;   // a font that can't be read is one that isn't there
        }
        return faces;
    }

    private static void add(List<Face> faces, File file, boolean collection, FontHeaders headers) {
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
            faces.add(new Face(file, headers.getName(), collection, headers.getFontFamily(), bold, italic, about.getWeightClass(), about.getWidthClass()));
        }
    }

    /** The best there is of a family, or null if there's none of it. */
    private static Face best(String family, boolean bold, boolean italic) {
        return installed().getOrDefault(family.toLowerCase(Locale.ROOT), List.of()).stream()
                .min(java.util.Comparator.comparingInt((Face face) -> (face.bold() == bold ? 0 : 2) + (face.italic() == italic ? 0 : 1))
                        .thenComparingInt(Face::odd).thenComparing(Face::file)).orElse(null);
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

    private Used first(Look look) throws IOException {
        String key = look.font() + '|' + look.bold() + look.italic();
        Used found = chosen.get(key);
        if (found == null) {
            List<String> names = new ArrayList<>(List.of(look.font()));
            names.addAll(SAME_ROOM.getOrDefault(look.font().toLowerCase(Locale.ROOT), List.of()));
            names.addAll(like(look.font()));
            for (String name : names) {
                found = use(name, look.bold(), look.italic());
                if (found != null) {
                    if (!name.equalsIgnoreCase(look.font())) {
                        replaced.put(look.font(), name);
                    }
                    break;
                }
            }
            if (found == null) {
                found = inside(look.bold(), look.italic());
                replaced.put(look.font(), "Liberation Sans");
            }
            chosen.put(key, found);
        }
        return found;
    }

    private Used use(String family, boolean bold, boolean italic) {
        Face face = best(family, bold, italic);
        if (face == null) {
            return null;
        }
        String key = face.file() + "|" + face.name() + '|' + bold + italic;
        if (!used.containsKey(key)) {
            Used made = null;
            try {
                made = new Used(pdf, load(face), bold && !face.bold(), italic && !face.italic());
            } catch (IOException | RuntimeException e) {
                made = null;   // it's damaged, or has no Unicode. Another will do
            }
            used.put(key, made);
        }
        return used.get(key);
    }

    private TrueTypeFont load(Face face) throws IOException {
        if (face.collection()) {
            TrueTypeCollection all = new TrueTypeCollection(face.file());
            open.add(all);
            return Objects.requireNonNull(all.getFontByName(face.name()));
        }
        TrueTypeFont font = new TTFParser().parse(new RandomAccessReadBufferedFile(face.file()));
        open.add(font);
        return font;
    }

    /** The one that PDFBox brings, for a computer with no fonts at all, as many a container is. */
    private Used inside(boolean bold, boolean italic) throws IOException {
        String key = "inside " + bold + italic;
        if (!used.containsKey(key)) {
            try (InputStream in = Objects.requireNonNull(PDDocument.class.getResourceAsStream(INSIDE))) {
                TrueTypeFont font = new TTFParser().parse(new org.apache.pdfbox.io.RandomAccessReadBuffer(in));
                open.add(font);
                used.put(key, new Used(pdf, font, bold, italic));
            }
        }
        return used.get(key);
    }

    /** The font for a character, or null if none has it. */
    Used of(Look look, int character) throws IOException {
        Used first = first(look);
        if (first.has(character)) {
            return first;
        }
        for (String name : WIDEST) {
            Used other = use(name, look.bold(), look.italic());
            if (other != null && other.has(character)) {
                return other;
            }
        }
        Used last = inside(look.bold(), look.italic());
        if (last.has(character)) {
            return last;
        }
        missing.add(Character.toString(character));
        return null;
    }

    /** The font that says how high a line is, whatever is in it. */
    Used of(Look look) throws IOException {
        return first(look);
    }

    Map<String, String> replaced() {
        return replaced;
    }

    Set<String> missing() {
        return missing;
    }

    @Override
    public void close() throws IOException {
        for (AutoCloseable each : open) {
            try {
                each.close();
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                throw new IOException(e);
            }
        }
    }
}
