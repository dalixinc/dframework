package com.dframework.dpaint.swing;

import com.dframework.dpaint.Clip;
import com.dframework.dpaint.PaintException;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.PictureFile.Opened;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.ImageIcon;

/** The computer's clipboard, as Swing has it. */
final class SwingClip implements Clip {

    /** The picture just as it is, which only this DPaint can read. */
    static final DataFlavor OWN = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType + ";class=" + BufferedImage.class.getName(),
            "DPaint picture");

    private final Supplier<Clipboard> clipboard;

    SwingClip() {
        this(() -> Toolkit.getDefaultToolkit().getSystemClipboard());
    }

    SwingClip(Supplier<Clipboard> clipboard) {
        this.clipboard = clipboard;
    }

    /** What's on the clipboard after copying: the picture for DPaint, and one that suits other programs. */
    private record Copied(BufferedImage own, Image others) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] {OWN, DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return flavor.equals(OWN) || flavor.equals(DataFlavor.imageFlavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return flavor.equals(OWN) ? own : others;
        }
    }

    @Override
    public void put(BufferedImage image) throws PaintException {
        try {
            clipboard.get().setContents(new Copied(image, Clip.forOthers(image, Clip.isWindows())), null);
        } catch (IllegalStateException e) {
            throw busy();
        }
    }

    @Override
    public List<Opened> take() throws PaintException {
        try {
            Transferable from = clipboard.get().getContents(null);
            if (from == null) {
                throw new PaintException(NO_PICTURE);
            }
            if (from.isDataFlavorSupported(OWN)) {
                return List.of(Clip.picture((BufferedImage) from.getTransferData(OWN)));
            }
            if (from.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                List<Opened> opened = new ArrayList<>();
                for (Object file : (List<?>) from.getTransferData(DataFlavor.javaFileListFlavor)) {
                    opened.add(PictureFile.open(((File) file).toPath()));
                }
                if (!opened.isEmpty()) {
                    return opened;
                }
            }
            if (from.isDataFlavorSupported(DataFlavor.imageFlavor)) {
                return List.of(Clip.picture(loaded((Image) from.getTransferData(DataFlavor.imageFlavor))));
            }
        } catch (IllegalStateException e) {
            throw busy();
        } catch (IOException | UnsupportedFlavorException e) {
            throw new PaintException("The picture on the clipboard can't be read.");
        }
        throw new PaintException(NO_PICTURE);
    }

    private static PaintException busy() {
        return new PaintException("Another program is using the clipboard. Try again in a moment.");
    }

    private static BufferedImage loaded(Image image) throws PaintException {
        if (image instanceof BufferedImage ready) {
            return ready;
        }
        ImageIcon loaded = new ImageIcon(image);   // waits for it
        if (loaded.getIconWidth() <= 0 || loaded.getIconHeight() <= 0) {
            throw new PaintException("The picture on the clipboard can't be read.");
        }
        BufferedImage copy = new BufferedImage(loaded.getIconWidth(), loaded.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = copy.createGraphics();
        g.drawImage(loaded.getImage(), 0, 0, null);
        g.dispose();
        return copy;
    }
}
