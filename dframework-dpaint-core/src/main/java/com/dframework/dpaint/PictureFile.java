package com.dframework.dpaint;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

/** Opens and saves PNG, JPEG, GIF and OpenRaster files. */
public final class PictureFile {

    /** The longest side a picture can have, in pixels. */
    public static final int LONGEST_SIDE = 10_000;
    /** The most pixels a picture can have: about what the largest phone cameras take. */
    public static final int MOST_PIXELS = 50_000_000;
    /** The most bytes a file can have. */
    public static final int MOST_BYTES = 200 << 20;

    private static final float JPEG_QUALITY = 0.92f;

    /** A kind of file to save as. */
    public enum Kind {
        PNG("PNG", "png", "image/png"),
        JPEG("JPEG", "jpg", "image/jpeg"),
        /** Keeps an animation, but has 256 colours at most in each frame. */
        GIF("GIF", "gif", "image/gif"),
        /** OpenRaster: keeps the layers. */
        ORA("ORA", "ora", "image/openraster");

        private final String label;
        private final String ending;
        private final String type;

        Kind(String label, String ending, String type) {
            this.label = label;
            this.ending = ending;
            this.type = type;
        }

        public String label() {
            return label;
        }

        /** What its files' names end with, without the dot. */
        public String ending() {
            return ending;
        }

        /** Its media type. */
        public String type() {
            return type;
        }

        /** The kind that loses the least of this picture, or this one if that does as well. */
        public static Kind best(Picture picture, Kind now) {
            return picture.isAnimation() ? GIF : picture.layers().size() > 1 ? ORA : now == null ? PNG : now;
        }

        /** The kind a file's name says it is, or {@code null} if it can't be saved as that. */
        public static Kind of(String name) {
            return switch (PictureFile.ending(name)) {
                case "png" -> PNG;
                case "jpg", "jpeg", "jfif", "jpe" -> JPEG;
                case "gif" -> GIF;
                case "ora" -> ORA;
                default -> null;
            };
        }
    }

    /** What a file of this kind doesn't keep of the picture, and what would, or empty if it keeps it all. */
    public static String lost(Picture picture, int frame, Kind kind) {
        String a = (kind == Kind.ORA ? "An " : "A ") + kind.label() + " file ";
        if (picture.frames() > 1 && kind != Kind.GIF) {
            return a + "can't be animated, so only frame " + (frame + 1) + " was saved. The animation is still open here. "
                    + "To keep it, save it as a GIF.";
        }
        if (picture.layers().size() > 1 && kind != Kind.ORA) {
            return a + "has no layers, so they were saved as one. They're still separate here. "
                    + (picture.frames() > 1 ? "No kind of file keeps both the animation and the layers."
                    : "To keep them, save the picture as an ORA file too.");
        }
        return "";
    }

    /**
     * A picture from a file.
     *
     * @param notice something to say about it, or empty
     */
    public record Opened(Picture picture, String notice) {

        /** What's seen in its first frame. */
        public BufferedImage image() {
            return picture.flat(0);
        }

        /** What there is to say when it's pasted, or empty: only what's seen in its first frame is. */
        public String pasteNotice() {
            return picture.frames() > 1 ? "The GIF is animated. Only its first frame was pasted. To keep them all, open it instead."
                    : "";
        }
    }

    private PictureFile() {
    }

    private static String ending(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** The name with this kind's ending in place of its own picture ending, or added if it has none. */
    public static String named(String name, Kind kind) {
        if (Kind.of(name) == kind) {
            return name;
        }
        String ending = ending(name);
        boolean picture = Kind.of(name) != null;
        return (picture ? name.substring(0, name.length() - ending.length() - 1) : name) + "." + kind.ending();
    }

    /** Says why a picture can't be this size, or does nothing if it can. */
    static void check(long width, long height) throws PaintException {
        if (width < 1 || height < 1) {
            throw new PaintException("The width and the height have to be 1 pixel or more.");
        }
        if (width > LONGEST_SIDE || height > LONGEST_SIDE || width * height > MOST_PIXELS) {
            throw new PaintException(String.format(Locale.ROOT, "%,d \u00d7 %,d pixels is too large. The most is %,d pixels a side, "
                    + "and %d million in all.", width, height, LONGEST_SIDE, MOST_PIXELS / 1_000_000));
        }
    }

    // ---- opening ----------------------------------------------------------------------------

    /** Opens a file on this computer. */
    public static Opened open(Path file) throws PaintException {
        try {
            if (Files.isDirectory(file)) {
                throw new PaintException("It's a folder, not a picture.");
            }
            if (Files.size(file) > MOST_BYTES) {
                throw new PaintException("The file is too large. The most is " + (MOST_BYTES >> 20) + " MB.");
            }
            return open(Files.readAllBytes(file));
        } catch (NoSuchFileException e) {
            throw new PaintException("There's no such file.");
        } catch (AccessDeniedException e) {
            throw new PaintException("You don't have permission to read it.");
        } catch (IOException e) {
            throw new PaintException("It can't be read: " + e.getMessage());
        }
    }

    /** Opens a file's contents. */
    public static Opened open(byte[] data) throws PaintException {
        if (data.length == 0) {
            throw new PaintException("The file is empty.");
        }
        if (OpenRaster.is(data)) {
            try {
                return OpenRaster.open(data);
            } catch (IOException | RuntimeException e) {
                throw new PaintException("The ORA file is damaged, or only part of it is there.");
            }
        }
        String kind = kind(data);
        if (kind == null) {
            throw new PaintException("It isn't a PNG, JPEG, GIF or ORA picture.");
        }
        ImageReader reader = ImageIO.getImageReadersByFormatName(kind).next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            reader.setInput(in);
            check(reader.getWidth(0), reader.getHeight(0));
            if (kind.equals("gif")) {
                return Gif.open(reader);
            }
            return new Opened(Picture.of(upright(reader.read(0), orientation(data, kind))), "");
        } catch (IOException | RuntimeException e) {   // the JDK's readers throw either for a damaged file
            if (kind.equals("jpeg") && String.valueOf(e.getMessage()).contains("Unsupported Image Type")) {
                throw new PaintException("It's a JPEG with colours for printing (CMYK), which DPaint can't read.");
            }
            throw new PaintException("The " + kind.toUpperCase(Locale.ROOT) + " file is damaged, or only part of it is there.");
        } finally {
            reader.dispose();
        }
    }

    /** The name of the reader for this file, whatever its name says it is, or {@code null}. */
    private static String kind(byte[] data) {
        if (startsWith(data, 0x89, 'P', 'N', 'G')) {
            return "png";
        }
        if (startsWith(data, 0xFF, 0xD8, 0xFF)) {
            return "jpeg";
        }
        return startsWith(data, 'G', 'I', 'F', '8') ? "gif" : null;
    }

    private static boolean startsWith(byte[] data, int... start) {
        for (int i = 0; i < start.length; i++) {
            if (i >= data.length || (data[i] & 0xFF) != start[i]) {
                return false;
            }
        }
        return true;
    }

    private static void draw(BufferedImage onto, BufferedImage image, AffineTransform where) {
        Graphics2D g = onto.createGraphics();
        g.drawImage(image, where, null);
        g.dispose();
    }

    /** A phone's photo can be stored on its side, with a note of which way up it goes. */
    private static BufferedImage upright(BufferedImage stored, int how) {
        int w = stored.getWidth();
        int h = stored.getHeight();
        AffineTransform turn = switch (how) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
            default -> new AffineTransform();
        };
        boolean sideways = how >= 5 && how <= 8;
        BufferedImage turned = new BufferedImage(sideways ? h : w, sideways ? w : h, BufferedImage.TYPE_INT_ARGB);
        draw(turned, stored, turn);
        return turned;
    }

    /** A JPEG's EXIF orientation, 1 to 8, or 1 if it doesn't say. */
    private static int orientation(byte[] data, String kind) {
        if (!kind.equals("jpeg")) {
            return 1;
        }
        try {
            ByteBuffer in = ByteBuffer.wrap(data);
            int at = 2;
            while ((in.get(at) & 0xFF) == 0xFF && (in.get(at + 1) & 0xFF) != 0xDA) {   // DA: the picture itself
                int length = in.getShort(at + 2) & 0xFFFF;
                if ((in.get(at + 1) & 0xFF) == 0xE1 && in.getInt(at + 4) == 0x45786966) {   // "Exif"
                    int start = at + 10;
                    in.order(in.getShort(start) == 0x4949 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
                    int entries = start + in.getInt(start + 4);
                    for (int i = 0; i < (in.getShort(entries) & 0xFFFF); i++) {
                        int entry = entries + 2 + 12 * i;
                        if (in.getShort(entry) == 0x0112) {
                            return in.getShort(entry + 8);
                        }
                    }
                    return 1;
                }
                at += 2 + length;
            }
        } catch (IndexOutOfBoundsException e) {
            // cut short or damaged: it doesn't say
        }
        return 1;
    }

    // ---- saving -----------------------------------------------------------------------------

    /** The picture as a file's contents, with this frame if it can have only one. A JPEG's see-through parts become white. */
    public static byte[] bytes(Picture picture, int frame, Kind kind) throws PaintException {
        try {
            if (kind == Kind.GIF) {
                return Gif.bytes(picture);
            }
            if (kind == Kind.ORA) {
                return OpenRaster.bytes(picture, frame);
            }
            BufferedImage image = picture.flat(frame);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (kind == Kind.PNG) {
                ImageIO.write(Picture.isSolid(image) ? copy(image, BufferedImage.TYPE_INT_RGB) : image, "png", out);
                return out.toByteArray();
            }
            ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
            try (ImageOutputStream to = ImageIO.createImageOutputStream(out)) {
                ImageWriteParam how = writer.getDefaultWriteParam();
                how.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                how.setCompressionQuality(JPEG_QUALITY);
                writer.setOutput(to);
                writer.write(null, new IIOImage(copy(image, BufferedImage.TYPE_INT_RGB), null, null), how);
            } finally {
                writer.dispose();
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new PaintException("It can't be saved: " + e.getMessage());
        }
    }

    /** A copy on white. */
    private static BufferedImage copy(BufferedImage image, int type) {
        BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), type);
        Graphics2D g = copy.createGraphics();
        g.drawImage(image, 0, 0, Color.WHITE, null);
        g.dispose();
        return copy;
    }

    /** Saves to a file on this computer, whose name says what kind it is. The old file stays until the new one is whole. */
    public static void save(Picture picture, int frame, Path file) throws PaintException {
        Kind kind = Kind.of(file.getFileName().toString());
        if (kind == null) {
            throw new PaintException("DPaint saves PNG, JPEG, GIF and ORA pictures, so the name has to end with .png, .jpg, .gif or .ora.");
        }
        byte[] data = bytes(picture, frame, kind);
        Path target = file.toAbsolutePath();
        Path part = null;
        try {
            if (Files.isSymbolicLink(target)) {
                target = target.toRealPath();   // saves the file it leads to, and keeps the link
            }
            if (Files.exists(target) && !Files.isWritable(target)) {
                throw new AccessDeniedException(target.toString());
            }
            part = target.resolveSibling("." + target.getFileName() + "." + System.nanoTime() + ".part");
            Files.write(part, data, StandardOpenOption.CREATE_NEW);
            if (Files.exists(target) && Files.getFileStore(target).supportsFileAttributeView("posix")) {
                Files.setPosixFilePermissions(part, Files.getPosixFilePermissions(target));
            }
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (NoSuchFileException e) {
            throw new PaintException("It can't be saved: that folder isn't there.");
        } catch (AccessDeniedException e) {
            throw new PaintException("It can't be saved: you don't have permission to write there.");
        } catch (IOException e) {
            throw new PaintException("It can't be saved: " + e.getMessage());
        } finally {
            if (part != null) {
                try {
                    Files.deleteIfExists(part);
                } catch (IOException e) {
                    // it's only a leftover
                }
            }
        }
    }
}
