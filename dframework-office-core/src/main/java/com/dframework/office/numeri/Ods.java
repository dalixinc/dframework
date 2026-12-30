package com.dframework.office.numeri;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/** What reading and writing OpenDocument spreadsheets have in common, and the zip that one is in. */
final class Ods {

    static final String TYPE = "application/vnd.oasis.opendocument.spreadsheet";
    /** The most that a file can have in it, once it's unzipped, and in one of its smaller parts. */
    static final long MOST_UNZIPPED = 1L << 30;
    private static final int MOST_SMALL = 64 << 20;
    private static final int MOST_PARTS = 10_000;

    static final Map<String, String> SPACES = Map.ofEntries(
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:office:1.0", "office"),
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:style:1.0", "style"),
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:text:1.0", "text"),
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:table:1.0", "table"),
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:drawing:1.0", "draw"),
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0", "fo"),
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:datastyle:1.0", "number"),
            Map.entry("urn:oasis:names:tc:opendocument:xmlns:config:1.0", "config"),
            Map.entry("urn:org:documentfoundation:names:experimental:calc:xmlns:calcext:1.0", "calcext"));

    /** An unzipped file: the small parts, which others there are, and how to read the large one. */
    record Parts(byte[] file, Map<String, byte[]> small, boolean macros) {
    }

    private Ods() {
    }

    /** The usual prefix of an element's namespace, whatever the file calls it. */
    static String space(XMLStreamReader xml) {
        return SPACES.getOrDefault(String.valueOf(xml.getNamespaceURI()), "");
    }

    static String attribute(XMLStreamReader xml, String space, String name) {
        for (int i = 0; i < xml.getAttributeCount(); i++) {
            if (xml.getAttributeLocalName(i).equals(name) && space.equals(SPACES.get(String.valueOf(xml.getAttributeNamespace(i))))) {
                return xml.getAttributeValue(i);
            }
        }
        return null;
    }

    /** The next thing. A file has no need of a document type, which could name other files or grow without end, so none may have one. */
    static int next(XMLStreamReader xml) throws XMLStreamException {
        int event = xml.next();
        if (event == XMLStreamReader.DTD || event == XMLStreamReader.ENTITY_REFERENCE) {
            throw new XMLStreamException("a document type");
        }
        return event;
    }

    /** Goes past the end of the element that's just started. */
    static void skip(XMLStreamReader xml) throws XMLStreamException {
        for (int depth = 1; depth > 0;) {
            int event = next(xml);
            depth += event == XMLStreamReader.START_ELEMENT ? 1 : event == XMLStreamReader.END_ELEMENT ? -1 : 0;
        }
    }

    static XMLStreamReader xml(InputStream in) throws XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, false);
        factory.setXMLResolver((publicId, systemId, base, space) -> new ByteArrayInputStream(new byte[0]));
        return factory.createXMLStreamReader(in);
    }

    /** Looks through the zip, and says if it isn't a spreadsheet that can be read. */
    static Parts parts(byte[] file) throws IOException {
        Map<String, byte[]> small = new HashMap<>();
        boolean content = false;
        boolean macros = false;
        long unzipped = 0;
        int many = 0;
        if (!whole(file)) {
            throw new SheetException("That file is damaged: its end is missing.");
        }
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file), StandardCharsets.UTF_8)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (++many > MOST_PARTS) {
                    throw new SheetException("That file has too many parts.");
                }
                String name = entry.getName();
                content |= name.equals("content.xml");
                macros |= (name.startsWith("Basic/") || name.startsWith("Scripts/")) && !name.endsWith("/");
                boolean wanted = name.equals("mimetype") || name.equals("styles.xml") || name.equals("settings.xml") || name.equals("META-INF/manifest.xml");
                ByteArrayOutputStream kept = new ByteArrayOutputStream();
                byte[] some = new byte[64 << 10];
                for (int read = zip.read(some); read >= 0; read = zip.read(some)) {
                    unzipped += read;
                    if (unzipped > MOST_UNZIPPED || wanted && kept.size() + read > MOST_SMALL) {
                        throw new SheetException("That file is too large once it's unzipped.");
                    }
                    if (wanted) {
                        kept.write(some, 0, read);
                    }
                }
                if (wanted) {
                    small.putIfAbsent(name, kept.toByteArray());
                }
            }
        } catch (ZipException | EOFException | IllegalArgumentException e) {
            throw new SheetException("That file is damaged, and can't be opened.", e);
        }
        String type = new String(small.getOrDefault("mimetype", new byte[0]), StandardCharsets.US_ASCII).strip();
        if (small.getOrDefault("META-INF/manifest.xml", new byte[0]).length > 0
                && new String(small.get("META-INF/manifest.xml"), StandardCharsets.UTF_8).contains("encryption-data")) {
            throw new SheetException("That file has a password, and DNumeri can't open those. Save it without one in the program it's from.");
        }
        if (!content || !type.isEmpty() && !type.equals(TYPE) && !type.equals(TYPE + "-template")) {
            throw new SheetException("That isn't a spreadsheet that DNumeri can open.");
        }
        return new Parts(file, small, macros);
    }

    /** Whether the list that every zip ends with is there. Without it, parts could be missing and nobody would know. */
    private static boolean whole(byte[] file) {
        for (int i = file.length - 22; i >= Math.max(0, file.length - 22 - 0xFFFF); i--) {
            if (file[i] == 'P' && file[i + 1] == 'K' && file[i + 2] == 5 && file[i + 3] == 6) {
                return true;
            }
        }
        return false;
    }

    /** The large part, which is read as it's unzipped. */
    static InputStream content(byte[] file) throws IOException {
        ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file), StandardCharsets.UTF_8);
        for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
            if (entry.getName().equals("content.xml")) {
                return new FilterInputStream(zip) { };
            }
        }
        throw new SheetException("That file is damaged, and can't be opened.");
    }
}
