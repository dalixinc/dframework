package com.dframework.office.verba;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** A picture as it is in its file: a PNG or a JPEG. It never changes, so many documents can share it. */
public final class PictureData {

    public enum Kind { PNG, JPEG }

    /** The most a picture can have, and the largest file: more would fill the memory once it's drawn. */
    public static final int MOST_PIXELS = 50_000_000;
    public static final int MOST_BYTES = 25 << 20;

    private final byte[] bytes;
    private final Kind kind;
    private final int width;
    private final int height;
    private final int hash;
    /** Null until it's been read. */
    private volatile Boolean damaged;

    private PictureData(byte[] bytes, Kind kind, int width, int height) {
        this.bytes = bytes;
        this.kind = kind;
        this.width = width;
        this.height = height;
        this.hash = Arrays.hashCode(bytes);
    }

    /**
     * A picture from a file's contents. What it is goes by how it starts, not its name. A GIF or a BMP becomes a PNG, and
     * only a moving GIF's first frame is kept.
     */
    public static PictureData of(byte[] file) throws DocException {
        PictureData made = owned(file);
        return made.bytes == file ? new PictureData(file.clone(), made.kind, made.width, made.height) : made;
    }

    /** The same, and it keeps these bytes and not a copy, so nothing else may change them. A large photo is then only in the memory once. */
    static PictureData owned(byte[] file) throws DocException {
        if (file.length > MOST_BYTES) {
            throw new DocException("That picture is too large. The most is " + (MOST_BYTES >> 20) + " MB.");
        }
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new DocException("That isn't a picture that DVerba can use. It can use PNG, JPEG, GIF and BMP.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || (long) width * height > MOST_PIXELS) {
                    throw new DocException("That picture is too large: " + width + " × " + height + " pixels. The most is "
                            + MOST_PIXELS / 1_000_000 + " million pixels.");
                }
                String format = reader.getFormatName();
                if (format.equalsIgnoreCase("png")) {
                    return new PictureData(file, Kind.PNG, width, height);
                }
                if (format.equalsIgnoreCase("jpeg")) {
                    return new PictureData(file, Kind.JPEG, width, height);
                }
                return of(reader.read(0));
            } finally {
                reader.dispose();
            }
        } catch (DocException e) {
            throw e;
        } catch (IOException | RuntimeException e) {   // some readers let a damaged file's nonsense out as it is
            throw new DocException("That picture is damaged, and can't be used.", e);
        }
    }

    /** A picture from the clipboard, as a PNG. */
    public static PictureData of(BufferedImage image) throws DocException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(image, "png", out)) {
                throw new DocException("That picture can't be made into a PNG.");
            }
        } catch (DocException e) {
            throw e;
        } catch (IOException e) {
            throw new DocException("That picture can't be made into a PNG.", e);
        }
        return new PictureData(out.toByteArray(), Kind.PNG, image.getWidth(), image.getHeight());
    }

    /**
     * The picture, about this large or larger, or null if it can't be read to its end. A large photo that's shown small is
     * never whole in the memory.
     */
    BufferedImage read(int wide, int high) {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            ImageReader reader = ImageIO.getImageReaders(in).next();
            try {
                reader.setInput(in, true, true);
                ImageReadParam how = reader.getDefaultReadParam();
                int each = Math.max(1, Math.min(width / Math.max(1, wide), height / Math.max(1, high)) / 2);
                how.setSourceSubsampling(each, each, 0, 0);
                BufferedImage image = reader.read(0, how);
                damaged = false;
                return image;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            damaged = true;
            return null;
        }
    }

    /** Whether it only starts as a picture does. A file that was cut short can't be told until it's read to its end. */
    public boolean damaged() {
        if (damaged == null) {
            read(1, 1);
        }
        return damaged;
    }

    /** Its file's contents. */
    public byte[] bytes() {
        return bytes.clone();
    }

    /** Not a copy, for writing out. */
    byte[] shared() {
        return bytes;
    }

    public Kind kind() {
        return kind;
    }

    /** In pixels. */
    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof PictureData data && data.hash == hash && Arrays.equals(data.bytes, bytes);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return kind + " " + width + " × " + height;
    }
}
