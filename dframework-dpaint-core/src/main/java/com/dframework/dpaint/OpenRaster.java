package com.dframework.dpaint;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * OpenRaster files, which keep a picture's layers. GIMP, Krita and others use them too. One is a zip with a PNG for each
 * layer, and a list of them, the top one first.
 */
final class OpenRaster {

    private static final String LIST = "stack.xml";
    private static final String TYPE = "image/openraster";
    private static final int THUMBNAIL = 256;

    private OpenRaster() {
    }

    /** Whether a zip is one of these: the first thing in it says so. */
    static boolean is(byte[] data) {
        return data.length > 60 && new String(data, 30, 60 - 30, StandardCharsets.US_ASCII).startsWith("mimetype" + TYPE);
    }

    // ---- opening ----------------------------------------------------------------------------

    /** Where a layer's picture is, and where it goes. */
    private record Entry(String name, String file, int x, int y, int opacity, boolean visible) {
    }

    static PictureFile.Opened open(byte[] data) throws IOException, PaintException {
        Element image = list(data);
        int width = (int) number(image, "w", 0);
        int height = (int) number(image, "h", 0);
        PictureFile.check(width, height);
        List<Entry> entries = new ArrayList<>();
        boolean[] mixed = {false};
        for (Node node = image.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element stack && stack.getTagName().equals("stack")) {
                gather(stack, 0, 0, 1, true, entries, mixed);
            }
        }
        if (entries.isEmpty()) {
            throw new PaintException("It has no layers.");
        }
        if (entries.size() > Picture.MOST_LAYERS) {
            throw new PaintException("It has " + entries.size() + " layers. The most is " + Picture.MOST_LAYERS + ".");
        }
        Picture.checkHeld((long) entries.size() * width * height);

        Map<String, BufferedImage> pictures = pictures(data, entries);
        List<Layer> layers = new ArrayList<>();
        for (Entry entry : entries.reversed()) {
            BufferedImage read = pictures.get(entry.file());
            if (read == null) {
                throw new IOException("no " + entry.file());
            }
            BufferedImage whole = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = whole.createGraphics();
            g.drawImage(read, entry.x(), entry.y(), null);
            g.dispose();
            layers.add(new Layer(entry.name(), entry.visible(), entry.opacity(), layers.isEmpty() && Picture.isSolid(whole),
                    List.of(whole)));
        }
        return new PictureFile.Opened(new Picture(width, height, layers, List.of(), 0), mixed[0]
                ? "Some of its layers are mixed in ways that DPaint doesn't have, so it can look different here." : "");
    }

    private static void gather(Element stack, int x, int y, double opacity, boolean visible, List<Entry> to, boolean[] mixed) {
        for (Node node = stack.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (!(node instanceof Element each)) {
                continue;
            }
            String how = each.getAttribute("composite-op");
            mixed[0] |= !how.isEmpty() && !how.equals("svg:src-over");
            int left = x + (int) number(each, "x", 0);
            int top = y + (int) number(each, "y", 0);
            double solid = opacity * Math.clamp(number(each, "opacity", 1), 0, 1);
            boolean shown = visible && !each.getAttribute("visibility").equals("hidden");
            if (each.getTagName().equals("stack")) {   // a group
                mixed[0] |= number(each, "opacity", 1) < 1;
                gather(each, left, top, solid, shown, to, mixed);
            } else if (each.getTagName().equals("layer")) {
                to.add(new Entry(each.getAttribute("name"), each.getAttribute("src"), left, top,
                        (int) Math.round(100 * solid), shown));
            }
        }
    }

    private static double number(Element of, String name, double otherwise) {
        String value = of.getAttribute(name);
        return value.isBlank() ? otherwise : Double.parseDouble(value);
    }

    private static Element list(byte[] data) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().equals(LIST)) {
                    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                    var reader = factory.newDocumentBuilder();
                    reader.setErrorHandler(null);
                    return reader.parse(new InputSource(new ByteArrayInputStream(zip.readNBytes(1 << 20)))).getDocumentElement();
                }
            }
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException(e);
        }
        throw new IOException("no " + LIST);
    }

    private static Map<String, BufferedImage> pictures(byte[] data, List<Entry> entries) throws IOException, PaintException {
        Map<String, BufferedImage> pictures = new HashMap<>();
        long held = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String name = entry.getName();
                if (entries.stream().anyMatch(each -> each.file().equals(name))) {
                    // PictureFile checks its size before reading it, so a small file can't turn into a huge picture.
                    byte[] png = zip.readNBytes(PictureFile.MOST_BYTES);
                    if (OpenRaster.is(png)) {
                        throw new IOException("a file inside itself");
                    }
                    BufferedImage picture = PictureFile.open(png).image();
                    held += (long) picture.getWidth() * picture.getHeight();
                    Picture.checkHeld(held);
                    pictures.put(name, picture);
                }
            }
        }
        return pictures;
    }

    // ---- saving -----------------------------------------------------------------------------

    static byte[] bytes(Picture picture, int frame) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            byte[] type = TYPE.getBytes(StandardCharsets.US_ASCII);
            ZipEntry first = new ZipEntry("mimetype");   // which has to be first, and not squeezed
            first.setMethod(ZipEntry.STORED);
            first.setSize(type.length);
            CRC32 sum = new CRC32();
            sum.update(type);
            first.setCrc(sum.getValue());
            zip.putNextEntry(first);
            zip.write(type);

            StringBuilder list = new StringBuilder("<?xml version='1.0' encoding='UTF-8'?>\n<image version=\"0.0.3\" w=\"")
                    .append(picture.width()).append("\" h=\"").append(picture.height()).append("\">\n <stack>\n");
            for (int i = picture.layers().size() - 1; i >= 0; i--) {
                Layer layer = picture.layers().get(i);
                list.append("  <layer name=\"").append(escaped(layer.name())).append("\" src=\"").append(file(i))
                        .append("\" x=\"0\" y=\"0\" opacity=\"").append(layer.opacity() / 100.0).append("\" visibility=\"")
                        .append(layer.visible() ? "visible" : "hidden").append("\" composite-op=\"svg:src-over\"/>\n");
            }
            put(zip, LIST, list.append(" </stack>\n</image>\n").toString().getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < picture.layers().size(); i++) {
                put(zip, file(i), png(picture.layers().get(i).picture(frame)));
            }
            BufferedImage flat = picture.flat(frame);
            put(zip, "mergedimage.png", png(flat));
            put(zip, "Thumbnails/thumbnail.png", png(small(flat)));
        }
        return out.toByteArray();
    }

    private static String file(int layer) {
        return "data/layer" + layer + ".png";
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static BufferedImage small(BufferedImage image) {
        double scale = Math.min(1, (double) THUMBNAIL / Math.max(image.getWidth(), image.getHeight()));
        BufferedImage small = new BufferedImage((int) Math.max(1, image.getWidth() * scale),
                (int) Math.max(1, image.getHeight() * scale), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, small.getWidth(), small.getHeight(), null);
        g.dispose();
        return small;
    }

    private static String escaped(String name) {
        return name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
