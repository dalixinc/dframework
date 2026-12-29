package com.dframework.office.fx;

import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.DocException;
import com.dframework.office.verba.PictureData;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;

/** What's copied, pasted and dropped, as JavaFX has it. */
final class FxClips {

    /** Says which of this DVerba's own copies it is. */
    static final DataFormat OWN = own();

    private static String copiedId = "";
    private static Doc copied;

    private FxClips() {
    }

    private static DataFormat own() {
        DataFormat known = DataFormat.lookupMimeType("application/x-dverba-document");
        return known == null ? new DataFormat("application/x-dverba-document") : known;
    }

    static ClipboardContent content(Doc doc) {
        copied = doc;
        copiedId = UUID.randomUUID().toString();
        ClipboardContent content = new ClipboardContent();
        content.put(OWN, copiedId);
        content.putString(Clipped.text(doc));
        byte[] rtf = Clipped.rtf(doc);
        if (rtf != null) {
            content.putRtf(new String(rtf, StandardCharsets.US_ASCII));
        }
        String html = Clipped.html(doc);
        if (html != null) {
            content.putHtml(html);
        }
        return content;
    }

    /** Every form that DVerba can use. One that can't be read is left out. */
    static Clipped read(Clipboard from) {
        if (copied != null && copiedId.equals(from.getContent(OWN))) {
            return new Clipped(copied, null, null, null, null, from.getString());
        }
        String rtf = from.hasRtf() ? from.getRtf() : null;
        return new Clipped(null, rtf == null ? null : rtf.getBytes(StandardCharsets.ISO_8859_1), from.hasHtml() ? from.getHtml() : null,
                from.hasFiles() ? from.getFiles().stream().map(File::toPath).toList() : null, from.hasImage() ? picture(from.getImage()) : null,
                from.hasString() ? from.getString() : null);
    }

    static PictureData picture(Image image) {
        if (image == null || image.isError() || image.getPixelReader() == null || image.getWidth() * image.getHeight() > PictureData.MOST_PIXELS) {
            return null;
        }
        int wide = (int) image.getWidth();
        int high = (int) image.getHeight();
        BufferedImage read = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB);
        int[] row = new int[wide];
        for (int y = 0; y < high; y++) {
            image.getPixelReader().getPixels(0, y, wide, 1, PixelFormat.getIntArgbInstance(), row, 0, wide);
            read.setRGB(0, y, wide, 1, row, 0, wide);
        }
        try {
            return PictureData.of(read);
        } catch (DocException e) {
            return null;
        }
    }
}
