package com.dframework.office.swing;

import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.DocException;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.PictureData;
import java.awt.Image;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

/** What's copied from a page, pasted into one and dropped on one, in the forms other programs know. */
final class PageTransfer extends TransferHandler {

    private static final long serialVersionUID = 1L;

    /** A document just as it is, which only this DVerba can read. */
    static final DataFlavor OWN = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType + ";class=" + Doc.class.getName(), "DVerba document");
    private static final DataFlavor RTF = new DataFlavor("text/rtf;class=java.io.InputStream", "Rich text");

    private final transient Supplier<Doc> copied;
    private final transient Consumer<Clipped> taken;
    private final boolean onlyFiles;

    /**
     * @param copied    what's selected, or null
     * @param taken     what to do with what's dropped
     * @param onlyFiles whether anything else that's dropped is refused
     */
    PageTransfer(Supplier<Doc> copied, Consumer<Clipped> taken, boolean onlyFiles) {
        this.copied = copied;
        this.taken = taken;
        this.onlyFiles = onlyFiles;
    }

    /** What's on the clipboard after copying. Each form is only made when a program asks for it. */
    record Copied(Doc doc) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] {OWN, RTF, DataFlavor.allHtmlFlavor, DataFlavor.stringFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return Arrays.asList(getTransferDataFlavors()).contains(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException, IOException {
            if (flavor.equals(OWN)) {
                return doc;
            }
            if (flavor.equals(DataFlavor.stringFlavor)) {
                return Clipped.text(doc);
            }
            Object made = flavor.equals(RTF) ? Clipped.rtf(doc) : flavor.equals(DataFlavor.allHtmlFlavor) ? Clipped.html(doc) : null;
            if (made == null) {
                throw new UnsupportedFlavorException(flavor);   // or its pictures are too much for that form
            }
            return made instanceof byte[] rtf ? new ByteArrayInputStream(rtf) : made;
        }
    }

    @Override
    public int getSourceActions(JComponent from) {
        return COPY;
    }

    @Override
    protected Transferable createTransferable(JComponent from) {
        Doc doc = copied.get();
        return doc == null ? null : new Copied(doc);
    }

    @Override
    public boolean canImport(TransferSupport support) {
        boolean files = support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
        if (!files && (onlyFiles || !(support.isDataFlavorSupported(DataFlavor.stringFlavor) || support.isDataFlavorSupported(DataFlavor.imageFlavor)
                || support.isDataFlavorSupported(DataFlavor.allHtmlFlavor)))) {
            return false;
        }
        if (support.isDrop() && (support.getSourceDropActions() & COPY) == COPY) {
            support.setDropAction(COPY);   // a move could have the file manager delete them
        }
        return true;
    }

    @Override
    public boolean importData(TransferSupport support) {
        if (!canImport(support)) {
            return false;
        }
        Clipped clipped = read(support.getTransferable());
        // Later, so that a question doesn't hold up the program it came from.
        SwingUtilities.invokeLater(() -> taken.accept(clipped));
        return true;
    }

    /** Every form that DVerba can use. One that can't be read is left out. */
    static Clipped read(Transferable from) {
        if (from == null) {
            return new Clipped(null, null, null, null, null, null);
        }
        Object own = get(from, OWN);
        if (own instanceof Doc doc) {
            return new Clipped(doc, null, null, null, null, (String) get(from, DataFlavor.stringFlavor));
        }
        List<Path> files = null;
        if (get(from, DataFlavor.javaFileListFlavor) instanceof List<?> list) {
            files = new ArrayList<>();
            for (Object file : list) {
                files.add(((File) file).toPath());
            }
        }
        PictureData picture = null;
        if (get(from, DataFlavor.imageFlavor) instanceof Image image) {
            try {
                BufferedImage loaded = loaded(image);
                picture = loaded == null ? null : PictureData.of(loaded);
            } catch (DocException e) {
                picture = null;
            }
        }
        return new Clipped(null, rtf(from), (String) get(from, DataFlavor.allHtmlFlavor), files, picture, (String) get(from, DataFlavor.stringFlavor));
    }

    private static Object get(Transferable from, DataFlavor flavor) {
        try {
            return from.isDataFlavorSupported(flavor) ? from.getTransferData(flavor) : null;
        } catch (IOException | UnsupportedFlavorException | RuntimeException e) {
            return null;
        }
    }

    private static byte[] rtf(Transferable from) {
        for (DataFlavor flavor : from.getTransferDataFlavors()) {
            if (flavor.isMimeTypeEqual("text/rtf") && flavor.getRepresentationClass() == InputStream.class && get(from, flavor) instanceof InputStream in) {
                try (in) {
                    return in.readNBytes(DocFile.MOST_BYTES + 1);
                } catch (IOException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private static BufferedImage loaded(Image image) {
        if (image instanceof BufferedImage ready) {
            return ready;
        }
        ImageIcon loaded = new ImageIcon(image);   // waits for it
        if (loaded.getIconWidth() <= 0 || loaded.getIconHeight() <= 0) {
            return null;
        }
        BufferedImage copy = new BufferedImage(loaded.getIconWidth(), loaded.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = copy.createGraphics();
        g.drawImage(loaded.getImage(), 0, 0, null);
        g.dispose();
        return copy;
    }
}
