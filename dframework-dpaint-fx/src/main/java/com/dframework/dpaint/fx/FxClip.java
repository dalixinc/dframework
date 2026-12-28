package com.dframework.dpaint.fx;

import com.dframework.dpaint.Clip;
import com.dframework.dpaint.PaintException;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.PictureFile.Opened;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;

/** The computer's clipboard, as JavaFX has it. */
final class FxClip implements Clip {

    /** Says which of DPaint's own pictures this is, as other programs' pictures can lose what's see-through. */
    static final DataFormat OWN = own("application/x-dpaint-picture");

    private String copiedId = "";
    private BufferedImage copied;

    private static DataFormat own(String name) {
        DataFormat known = DataFormat.lookupMimeType(name);
        return known == null ? new DataFormat(name) : known;
    }

    @Override
    public void put(BufferedImage image) throws PaintException {
        if (!Clipboard.getSystemClipboard().setContent(content(image))) {
            throw new PaintException("Another program is using the clipboard. Try again in a moment.");
        }
    }

    /** What copying puts there: which picture it is, for DPaint, and one that suits other programs. */
    ClipboardContent content(BufferedImage image) {
        copied = image;
        copiedId = UUID.randomUUID().toString();
        BufferedImage others = Clip.forOthers(image, Clip.isWindows());
        int w = others.getWidth();
        int h = others.getHeight();
        WritableImage shown = new WritableImage(w, h);
        shown.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), others.getRGB(0, 0, w, h, null, 0, w), 0, w);
        ClipboardContent content = new ClipboardContent();
        content.put(OWN, copiedId);
        content.putImage(shown);
        return content;
    }

    @Override
    public List<Opened> take() throws PaintException {
        Clipboard clipboard = Clipboard.getSystemClipboard();
        ClipboardContent content = new ClipboardContent();
        for (DataFormat format : List.of(OWN, DataFormat.FILES, DataFormat.IMAGE)) {
            Object found = clipboard.hasContent(format) ? clipboard.getContent(format) : null;
            if (found != null) {
                content.put(format, found);
            }
        }
        return take(content);
    }

    List<Opened> take(ClipboardContent from) throws PaintException {
        if (copied != null && copiedId.equals(from.get(OWN))) {
            return List.of(Clip.picture(copied));
        }
        if (from.hasFiles() && !from.getFiles().isEmpty()) {
            List<Opened> opened = new ArrayList<>();
            for (File file : from.getFiles()) {
                opened.add(PictureFile.open(file.toPath()));
            }
            return opened;
        }
        if (!from.hasImage()) {
            throw new PaintException(NO_PICTURE);
        }
        Image image = from.getImage();
        if (image == null || image.isError() || image.getPixelReader() == null) {
            throw new PaintException("The picture on the clipboard can't be read.");
        }
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        BufferedImage read = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            image.getPixelReader().getPixels(0, y, w, 1, PixelFormat.getIntArgbInstance(), row, 0, w);
            read.setRGB(0, y, w, 1, row, 0, w);
        }
        return List.of(Clip.picture(read));
    }
}
