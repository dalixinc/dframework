package com.dframework.dpaint;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.awt.image.WritableRaster;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import org.w3c.dom.Node;

/** GIFs, still or animated. */
final class Gif {

    /** {@link Picture#loops} for a GIF that doesn't say, which is played once. */
    static final int ONCE = -1;

    private static final int MOST_COLOURS = 256;
    /** A see-through pixel's place among a frame's colours. */
    private static final int NOTHING = 0;

    private Gif() {
    }

    // ---- opening ----------------------------------------------------------------------------

    static PictureFile.Opened open(ImageReader reader) throws IOException, PaintException {
        BufferedImage first = reader.read(0);
        int left = number(reader.getImageMetadata(0), "ImageDescriptor", "imageLeftPosition", 0);
        int top = number(reader.getImageMetadata(0), "ImageDescriptor", "imageTopPosition", 0);
        // A frame can be smaller than the GIF, and somewhere inside it.
        int wide = Math.max(left + first.getWidth(), number(reader.getStreamMetadata(), "LogicalScreenDescriptor",
                "logicalScreenWidth", 0));
        int high = Math.max(top + first.getHeight(), number(reader.getStreamMetadata(), "LogicalScreenDescriptor",
                "logicalScreenHeight", 0));
        PictureFile.check(wide, high);

        BufferedImage screen = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB);
        List<BufferedImage> frames = new ArrayList<>();
        List<Integer> delays = new ArrayList<>();
        String notice = "";
        for (int i = 0;; i++) {
            BufferedImage frame;
            IIOMetadata about;
            try {
                frame = i == 0 ? first : reader.read(i);
                about = reader.getImageMetadata(i);
            } catch (IndexOutOfBoundsException e) {
                break;   // that was the last
            } catch (IOException | RuntimeException e) {
                notice = "This GIF is damaged after frame " + i + ", so the rest was left out.";
                break;
            }
            if ((i + 1L) * wide * high > Picture.MOST_HELD) {
                return new PictureFile.Opened(Picture.of(frames.getFirst()),
                        "This animated GIF is too large to keep all of it. Only its first frame was opened.");
            }
            String after = word(about, "GraphicControlExtension", "disposalMethod", "none");
            BufferedImage before = after.equals("restoreToPrevious") ? copy(screen) : null;
            int x = number(about, "ImageDescriptor", "imageLeftPosition", 0);
            int y = number(about, "ImageDescriptor", "imageTopPosition", 0);
            Graphics2D g = screen.createGraphics();
            g.drawImage(frame, x, y, null);
            frames.add(copy(screen));
            delays.add(number(about, "GraphicControlExtension", "delayTime", 0));
            if (after.equals("restoreToBackgroundColor")) {
                g.setComposite(AlphaComposite.Clear);
                g.fillRect(x, y, frame.getWidth(), frame.getHeight());
            }
            g.dispose();
            screen = before == null ? screen : before;
        }
        if (frames.size() == 1) {
            return new PictureFile.Opened(Picture.of(frames.getFirst()), notice);
        }
        boolean paper = frames.stream().allMatch(Picture::isSolid);
        return new PictureFile.Opened(new Picture(wide, high, List.of(new Layer("Animation", true, 100, paper, frames)),
                delays, loops(reader.getImageMetadata(0))), notice);
    }

    private static BufferedImage copy(BufferedImage image) {
        BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int[] from = Picture.pixels(image);
        System.arraycopy(from, 0, Picture.pixels(copy), 0, from.length);
        return copy;
    }

    private static int number(IIOMetadata about, String part, String name, int otherwise) {
        return Integer.parseInt(word(about, part, name, String.valueOf(otherwise)));
    }

    private static String word(IIOMetadata about, String part, String name, String otherwise) {
        Node node = about == null ? null : child(about.getAsTree(about.getNativeMetadataFormatName()), part);
        Node value = node == null ? null : node.getAttributes().getNamedItem(name);
        return value == null ? otherwise : value.getNodeValue();
    }

    private static Node child(Node of, String name) {
        for (Node node = of.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeName().equals(name)) {
                return node;
            }
        }
        return null;
    }

    private static int loops(IIOMetadata about) {
        Node all = child(about.getAsTree(about.getNativeMetadataFormatName()), "ApplicationExtensions");
        for (Node node = all == null ? null : all.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof IIOMetadataNode one && one.getUserObject() instanceof byte[] data && data.length >= 3
                    && data[0] == 1 && "NETSCAPE".equals(one.getAttribute("applicationID"))) {
                return data[1] & 0xFF | (data[2] & 0xFF) << 8;
            }
        }
        return ONCE;
    }

    // ---- saving -----------------------------------------------------------------------------

    static byte[] bytes(Picture picture) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream to = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(to);
            writer.prepareWriteSequence(null);
            boolean solid = true;
            for (int i = 0; i < picture.frames() && solid; i++) {
                solid = Picture.isSolid(picture.flat(i));
            }
            Area all = new Area(0, 0, picture.width(), picture.height());
            int[] before = null;
            for (int i = 0; i < picture.frames(); i++) {
                int[] pixels = Picture.pixels(picture.flat(i));
                // Where nothing shows through, only what's different from the frame before has to be there.
                Area part = solid && before != null ? different(before, pixels, picture.width(), picture.height()) : all;
                BufferedImage frame = indexed(pixels, picture.width(), part);
                IIOMetadata about = writer.getDefaultImageMetadata(new ImageTypeSpecifier(frame), null);
                describe(about, part, picture, i, solid);
                writer.writeToSequence(new IIOImage(frame, null, about), null);
                before = pixels;
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static Area different(int[] before, int[] now, int width, int height) {
        int left = width;
        int right = -1;
        int top = height;
        int bottom = -1;
        for (int y = 0; y < height; y++) {
            int start = y * width;
            int first = Arrays.mismatch(before, start, start + width, now, start, start + width);
            if (first < 0) {
                continue;
            }
            int last = width - 1;
            while (before[start + last] == now[start + last]) {
                last--;
            }
            left = Math.min(left, first);
            right = Math.max(right, last);
            top = Math.min(top, y);
            bottom = y;
        }
        return right < 0 ? new Area(0, 0, 1, 1) : new Area(left, top, right - left + 1, bottom - top + 1);
    }

    private static void describe(IIOMetadata about, Area part, Picture picture, int frame, boolean solid) throws IOException {
        String format = about.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) about.getAsTree(format);
        IIOMetadataNode place = (IIOMetadataNode) child(root, "ImageDescriptor");
        place.setAttribute("imageLeftPosition", String.valueOf(part.x()));
        place.setAttribute("imageTopPosition", String.valueOf(part.y()));
        if (!picture.delays().isEmpty()) {
            IIOMetadataNode control = (IIOMetadataNode) child(root, "GraphicControlExtension");
            control.setAttribute("disposalMethod", solid ? "doNotDispose" : "restoreToBackgroundColor");
            control.setAttribute("delayTime", String.valueOf(picture.delays().get(frame)));
            if (frame == 0 && picture.loops() != ONCE) {
                IIOMetadataNode loop = new IIOMetadataNode("ApplicationExtension");
                loop.setAttribute("applicationID", "NETSCAPE");
                loop.setAttribute("authenticationCode", "2.0");
                loop.setUserObject(new byte[] {1, (byte) picture.loops(), (byte) (picture.loops() >> 8)});
                IIOMetadataNode extensions = new IIOMetadataNode("ApplicationExtensions");
                extensions.appendChild(loop);
                root.appendChild(extensions);
            }
        }
        about.setFromTree(format, root);
    }

    /** This part of a frame with 256 colours at most: its own if it has no more than that, or else the nearest. */
    private static BufferedImage indexed(int[] pixels, int width, Area part) {
        int[] count = new int[1 << 15];
        long[][] sums = new long[3][1 << 15];
        Map<Integer, Integer> own = new HashMap<>();
        boolean through = false;
        for (int y = part.y(); y < part.y() + part.height(); y++) {
            for (int at = y * width + part.x(); at < y * width + part.x() + part.width(); at++) {
                int pixel = pixels[at];
                if (pixel >= 0 && pixel >>> 24 < 128) {
                    through = true;
                    continue;
                }
                if (own.size() <= MOST_COLOURS) {
                    own.putIfAbsent(pixel & 0xFFFFFF, own.size());
                }
                int group = group(pixel);
                count[group]++;
                for (int channel = 0; channel < 3; channel++) {
                    sums[channel][group] += pixel >> 16 - 8 * channel & 0xFF;
                }
            }
        }
        int first = through ? 1 : 0;
        boolean exact = own.size() + first <= MOST_COLOURS;
        int[] colours = new int[MOST_COLOURS];
        int[] nearest = new int[1 << 15];
        int used = first;
        if (exact) {
            own.forEach((colour, place) -> colours[first + place] = colour);
            used += own.size();
        } else {
            for (List<Integer> box : boxes(count, MOST_COLOURS - first)) {
                long pixelsIn = 0;
                long[] sum = new long[3];
                for (int group : box) {
                    pixelsIn += count[group];
                    nearest[group] = used;
                    for (int channel = 0; channel < 3; channel++) {
                        sum[channel] += sums[channel][group];
                    }
                }
                colours[used++] = (int) (sum[0] / pixelsIn) << 16 | (int) (sum[1] / pixelsIn) << 8 | (int) (sum[2] / pixelsIn);
            }
        }
        used = Math.max(2, used);
        IndexColorModel palette = new IndexColorModel(8, used, colours, 0, false, through ? NOTHING : -1,
                java.awt.image.DataBuffer.TYPE_BYTE);
        BufferedImage frame = new BufferedImage(part.width(), part.height(), BufferedImage.TYPE_BYTE_INDEXED, palette);
        WritableRaster raster = frame.getRaster();
        int[] row = new int[part.width()];
        for (int y = 0; y < part.height(); y++) {
            for (int x = 0; x < row.length; x++) {
                int pixel = pixels[(part.y() + y) * width + part.x() + x];
                row[x] = pixel >= 0 && pixel >>> 24 < 128 ? NOTHING
                        : exact ? first + own.get(pixel & 0xFFFFFF) : nearest[group(pixel)];
            }
            raster.setPixels(0, y, row.length, 1, row);
        }
        return frame;
    }

    /** Colours this close count as one: the top five bits of red, green and blue. */
    private static int group(int pixel) {
        return pixel >> 9 & 0x7C00 | pixel >> 6 & 0x3E0 | pixel >> 3 & 0x1F;
    }

    /** Shares the colours that are used among this many boxes, splitting whichever has the most pixels and the widest range. */
    private static List<List<Integer>> boxes(int[] count, int most) {
        record Box(List<Integer> groups, int shift, long score) {
            static Box of(List<Integer> groups, int[] count) {
                int widest = 0;
                int shift = 0;
                for (int each = 0; each <= 10; each += 5) {
                    int from = 31;
                    int to = 0;
                    for (int group : groups) {
                        from = Math.min(from, group >> each & 31);
                        to = Math.max(to, group >> each & 31);
                    }
                    if (to - from > widest) {
                        widest = to - from;
                        shift = each;
                    }
                }
                return new Box(groups, shift, groups.stream().mapToLong(group -> count[group]).sum() * widest);
            }
        }
        List<Integer> all = new ArrayList<>();
        for (int group = 0; group < count.length; group++) {
            if (count[group] > 0) {
                all.add(group);
            }
        }
        PriorityQueue<Box> boxes = new PriorityQueue<>(Comparator.comparingLong(Box::score).reversed());
        boxes.add(Box.of(all, count));
        while (boxes.size() < most && boxes.peek().score() > 0) {
            Box box = boxes.poll();
            List<Integer> sorted = new ArrayList<>(box.groups());
            sorted.sort(Comparator.comparingInt(group -> group >> box.shift() & 31));
            long half = sorted.stream().mapToLong(group -> count[group]).sum() / 2;
            int split = 0;
            for (long sofar = 0; split < sorted.size() - 1 && (split == 0 || sofar < half); split++) {
                sofar += count[sorted.get(split)];
            }
            boxes.add(Box.of(List.copyOf(sorted.subList(0, split)), count));
            boxes.add(Box.of(List.copyOf(sorted.subList(split, sorted.size())), count));
        }
        return boxes.stream().map(Box::groups).toList();
    }
}
