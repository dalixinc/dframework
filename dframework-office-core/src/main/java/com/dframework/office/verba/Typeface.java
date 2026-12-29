package com.dframework.office.verba;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import org.apache.fontbox.ttf.CmapLookup;
import org.apache.fontbox.ttf.HorizontalHeaderTable;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeCollection;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.pdmodel.PDDocument;

/**
 * A font's file, and what it says of itself. The screens draw with this very file, so that lines end where they do in a PDF.
 * Every measurement is for a size of 1.
 */
public final class Typeface {

    private static final String INSIDE = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";
    private static final float NOT_KNOWN = Float.NaN;
    private static final float NOT_THERE = -1;

    private final File file;
    private final int index;
    private final String name;
    private final String family;
    private final boolean thicken;
    private final boolean lean;
    private final double ascent;
    private final double descent;
    private final double gap;
    private final TrueTypeFont font;
    private final CmapLookup glyphs;
    private final double units;
    private final float[] widths = new float[0x3000];
    private final Map<Integer, Float> others = new ConcurrentHashMap<>();

    /**
     * @param file  where it is, or null for the one that comes with DVerba
     * @param index which one in the file, or less than 0 if it has only one
     */
    Typeface(File file, int index, String name, String family, boolean thicken, boolean lean) throws IOException {
        this.file = file;
        this.index = index;
        this.name = name;
        this.family = family;
        this.thicken = thicken;
        this.lean = lean;
        this.font = load();
        this.glyphs = font.getUnicodeCmapLookup();
        this.units = font.getUnitsPerEm();
        HorizontalHeaderTable header = font.getHorizontalHeader();
        this.ascent = header.getAscender() / units;
        this.descent = -header.getDescender() / units;
        this.gap = Math.max(0, header.getLineGap() / units);
        Arrays.fill(widths, NOT_KNOWN);
    }

    /** The file, opened again: a PDF needs one of its own, to take what it uses out of. */
    TrueTypeFont load() throws IOException {
        if (file == null) {
            try (InputStream in = stream()) {
                return new TTFParser().parse(new RandomAccessReadBuffer(in));
            }
        }
        return index < 0 ? new TTFParser().parse(new RandomAccessReadBufferedFile(file))
                : Objects.requireNonNull(new TrueTypeCollection(file).getFontByName(name));
    }

    /** Its file, or empty for the one that comes with DVerba. */
    public Optional<File> file() {
        return Optional.ofNullable(file);
    }

    /** The file's contents. */
    public InputStream stream() throws IOException {
        return file == null ? Objects.requireNonNull(PDDocument.class.getResourceAsStream(INSIDE)) : Files.newInputStream(file.toPath());
    }

    /** Which one it is in its file. */
    public int index() {
        return Math.max(0, index);
    }

    /** Its family's name, such as Liberation Sans. */
    public String family() {
        return family;
    }

    /** Whether it has to be drawn bold, because the family has no bold of its own. */
    public boolean thicken() {
        return thicken;
    }

    /** Whether it has to be leant over, because the family has no italic of its own. */
    public boolean lean() {
        return lean;
    }

    public double ascent() {
        return ascent;
    }

    public double descent() {
        return descent;
    }

    double gap() {
        return gap;
    }

    boolean has(int character) {
        return measured(character) >= 0;
    }

    /** How wide a character is. */
    double width(int character) {
        return Math.max(0, measured(character));
    }

    private float measured(int character) {
        if (character < widths.length) {
            float width = widths[character];
            return Float.isNaN(width) ? widths[character] = read(character) : width;
        }
        return others.computeIfAbsent(character, this::read);
    }

    private float read(int character) {
        synchronized (font) {   // it reads its file as it's asked
            try {
                int glyph = glyphs.getGlyphId(character);
                return glyph == 0 ? NOT_THERE : (float) (font.getAdvanceWidth(glyph) / units);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    @Override
    public String toString() {
        return name;
    }
}
