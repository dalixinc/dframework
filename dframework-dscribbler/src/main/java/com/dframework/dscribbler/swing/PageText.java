package com.dframework.dscribbler.swing;

import com.dframework.dscribbler.NotesDesk;
import com.dframework.dscribbler.Pictures;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JTextPane;
import javax.swing.SizeRequirements;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.Element;
import javax.swing.text.ParagraphView;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.StyledEditorKit;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;

/**
 * The page's text, with its pictures in it. {@link #getText} and {@link #setText} use the page file's text, with a
 * marker for each picture; in the document each picture is one character, so the keys treat it as one.
 */
final class PageText extends JTextPane {

    private static final long serialVersionUID = 1L;

    /** Text with markers, copied from a page: only DScribbler reads it. */
    private static final DataFlavor NOTES = new DataFlavor("application/x-dscribbler-notes;class=java.lang.String",
            "DScribbler notes");

    private final transient NotesDesk desk;
    private boolean asking = true;

    /** Asks before this many pictures are removed. */
    transient IntPredicate confirm = count -> true;

    /** Told why a paste didn't work. */
    transient Consumer<String> problem = message -> { };

    PageText(NotesDesk desk) {
        this.desk = desk;
        setEditorKit(new Fitting());
        ((AbstractDocument) getDocument()).setDocumentFilter(new AskFirst());
        setTransferHandler(new Clip());
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int at = pictureAt(e.getPoint());
                if (at >= 0 && SwingUtilities.isLeftMouseButton(e) && isEnabled()) {
                    select(at, at + 1);
                }
            }
        });
    }

    /** Never wider than the space it has, whatever is on it: a wide picture shrinks instead. */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        boolean other = width != getWidth();
        super.setBounds(x, y, width, height);
        if (other) {
            measureAgain(getUI().getRootView(this));   // pictures shrink to fit, so their sizes may have changed
        }
    }

    /** Has the lines with pictures laid out again. */
    private static void measureAgain(View view) {
        if (view.getViewCount() == 0 && StyleConstants.getIcon(view.getAttributes()) instanceof Picture) {
            view.preferenceChanged(null, true, true);
        }
        for (int i = 0; i < view.getViewCount(); i++) {
            measureAgain(view.getView(i));
        }
    }

    // ---- the page file's text ---------------------------------------------------------------

    /** The text, with a marker for each picture. */
    @Override
    public String getText() {
        return marked(0, getDocument().getLength());
    }

    /** Replaces everything, asking nothing. */
    @Override
    public void setText(String text) {
        quietly(() -> {
            try {
                getDocument().remove(0, getDocument().getLength());
                setCaretPosition(0);
                insert(text);
            } catch (BadLocationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Puts text and its pictures where the cursor is, in place of what's selected. */
    void insert(String marked) {
        int before = getDocument().getLength();
        int selected = getSelectionEnd() - getSelectionStart();
        if (selected > 0) {
            replaceSelection("");
            if (getDocument().getLength() == before) {
                return;   // it had a picture, and the answer was no
            }
        }
        try {
            for (Pictures.Piece piece : desk.pieces(marked)) {
                SimpleAttributeSet how = new SimpleAttributeSet();
                if (piece.picture() != null) {
                    StyleConstants.setIcon(how, new Picture(piece.picture()));
                }
                getDocument().insertString(getCaretPosition(),
                        piece.picture() == null ? piece.text() : String.valueOf(Pictures.PLACE), how);
            }
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    private String marked(int start, int end) {
        try {
            StringBuilder text = new StringBuilder(getDocument().getText(start, end - start));
            List<Integer> places = places(start, end);
            for (int i = places.size() - 1; i >= 0; i--) {   // from the end, so the places before stay right
                int at = places.get(i);
                text.replace(at - start, at - start + 1, Pictures.marker(at(at).name));
            }
            return text.toString();
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Where the pictures are between these. */
    private List<Integer> places(int start, int end) {
        List<Integer> places = new ArrayList<>();
        StyledDocument doc = getStyledDocument();
        for (int i = start; i < end;) {
            Element run = doc.getCharacterElement(i);
            if (at(i) != null) {
                places.add(i);
                i++;
            } else {
                i = Math.max(i + 1, run.getEndOffset());
            }
        }
        return places;
    }

    /** The picture at this place in the document, or {@code null}. */
    private Picture at(int offset) {
        return StyleConstants.getIcon(getStyledDocument().getCharacterElement(offset).getAttributes())
                instanceof Picture picture ? picture : null;
    }

    /** The place of the picture under this point, or -1. */
    int pictureAt(Point point) {
        int near = viewToModel2D(point);
        for (int i = Math.max(0, near - 1); i <= near && i < getDocument().getLength(); i++) {
            Picture picture = at(i);
            if (picture == null) {
                continue;
            }
            try {
                Rectangle2D left = modelToView2D(i);
                if (left != null && new Rectangle((int) left.getX(), (int) left.getMaxY() - picture.getIconHeight(),
                        picture.getIconWidth(), picture.getIconHeight()).contains(point)) {
                    return i;
                }
            } catch (BadLocationException e) {
                return -1;
            }
        }
        return -1;
    }

    /** Asks, then removes the picture at this place. */
    void removePicture(int at) {
        try {
            getDocument().remove(at, 1);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
    }

    void quietly(Runnable work) {
        boolean was = asking;
        asking = false;
        try {
            work.run();
        } finally {
            asking = was;
        }
    }

    /**
     * Lines as wide as the page and no wider. Left alone, Swing takes pictures side by side, or a long web address, for
     * a word that can't be broken, and makes the line wide enough to hold it.
     */
    private static final class Fitting extends StyledEditorKit {

        private static final long serialVersionUID = 1L;

        @Override
        public ViewFactory getViewFactory() {
            ViewFactory usual = super.getViewFactory();
            return element -> AbstractDocument.ParagraphElementName.equals(element.getName())
                    ? new ParagraphView(element) {
                        @Override
                        protected SizeRequirements calculateMinorAxisRequirements(int axis, SizeRequirements was) {
                            SizeRequirements size = super.calculateMinorAxisRequirements(axis, was);
                            size.minimum = 0;
                            return size;
                        }
                    } : usual.create(element);
        }
    }

    /** Asks before anything typed, cut or deleted takes a picture with it. */
    private final class AskFirst extends DocumentFilter {

        private boolean allowed(int offset, int length) {
            int count = asking && length > 0 ? places(offset, offset + length).size() : 0;
            return count == 0 || confirm.test(count);
        }

        @Override
        public void remove(FilterBypass doc, int offset, int length) throws BadLocationException {
            if (allowed(offset, length)) {
                doc.remove(offset, length);
            }
        }

        @Override
        public void replace(FilterBypass doc, int offset, int length, String text, AttributeSet how)
                throws BadLocationException {
            if (allowed(offset, length)) {
                doc.replace(offset, length, text, how);
            }
        }
    }

    // ---- the clipboard ----------------------------------------------------------------------

    /** Cut, copy and paste, with pictures. */
    private final class Clip extends TransferHandler {

        private static final long serialVersionUID = 1L;

        @Override
        public int getSourceActions(JComponent c) {
            return COPY_OR_MOVE;
        }

        @Override
        protected Transferable createTransferable(JComponent c) {
            int start = getSelectionStart();
            int end = getSelectionEnd();
            if (start == end) {
                return null;
            }
            List<Integer> places = places(start, end);
            try {
                String words = getDocument().getText(start, end - start);
                if (places.isEmpty()) {
                    return new StringSelection(words);
                }
                StringBuilder rest = new StringBuilder(words);
                for (int i = places.size() - 1; i >= 0; i--) {
                    rest.deleteCharAt(places.get(i) - start);
                }
                return new Copied(marked(start, end), rest.toString(),
                        places.size() == 1 && rest.isEmpty() ? at(places.getFirst()).image.getImage() : null);
            } catch (BadLocationException e) {
                return null;
            }
        }

        @Override
        protected void exportDone(JComponent source, Transferable data, int action) {
            if (action == MOVE && data != null) {
                replaceSelection("");
            }
        }

        @Override
        public boolean canImport(TransferSupport support) {
            return isEditable() && isEnabled() && (support.isDataFlavorSupported(DataFlavor.stringFlavor)
                    || !support.isDrop() && (support.isDataFlavorSupported(NOTES)
                            || support.isDataFlavorSupported(DataFlavor.imageFlavor)
                            || support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)));
        }

        @Override
        public boolean importData(TransferSupport support) {
            if (!canImport(support)) {
                return false;
            }
            try {
                if (support.isDrop()) {
                    setCaretPosition(((JTextPane.DropLocation) support.getDropLocation()).getIndex());
                    replaceSelection((String) support.getTransferable().getTransferData(DataFlavor.stringFlavor));
                } else {
                    paste(support.getTransferable());
                }
                return true;
            } catch (IOException | UnsupportedFlavorException e) {
                problem.accept(e instanceof IOException ? e.getMessage() : "There's nothing there to paste.");
                return false;
            }
        }

        private void paste(Transferable from) throws IOException, UnsupportedFlavorException {
            if (from.isDataFlavorSupported(NOTES)) {
                insert(desk.adopt((String) from.getTransferData(NOTES)));
                return;
            }
            if (from.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                List<?> files = (List<?>) from.getTransferData(DataFlavor.javaFileListFlavor);
                insert(desk.addPictures(files.stream().map(f -> ((File) f).toPath()).toList()));
                return;
            }
            boolean image = from.isDataFlavorSupported(DataFlavor.imageFlavor);
            String text = from.isDataFlavorSupported(DataFlavor.stringFlavor)
                    ? (String) from.getTransferData(DataFlavor.stringFlavor) : null;
            if (Pictures.pasteText(text, image)) {
                replaceSelection(text.replace("\r\n", "\n").replace('\r', '\n'));
            } else if (image) {
                insert(desk.addPicture(png((Image) from.getTransferData(DataFlavor.imageFlavor))));
            }
        }
    }

    private static byte[] png(Image image) throws IOException {
        ImageIcon loaded = new ImageIcon(image);   // waits for it
        int width = loaded.getIconWidth();
        int height = loaded.getIconHeight();
        if (width <= 0 || height <= 0) {
            throw new IOException("The picture on the clipboard can't be read.");
        }
        BufferedImage copy;
        if (image instanceof BufferedImage ready) {
            copy = ready;
        } else {
            copy = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = copy.createGraphics();
            g.drawImage(image, 0, 0, null);
            g.dispose();
        }
        return Pictures.png(width, height, copy.getRGB(0, 0, width, height, null, 0, width));
    }

    /** What's on the clipboard after copying pictures: all of it for DScribbler, the words or the picture for others. */
    private record Copied(String marked, String words, Image image) implements Transferable {

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            List<DataFlavor> flavors = new ArrayList<>(List.of(NOTES));
            if (image != null) {
                flavors.add(DataFlavor.imageFlavor);
            }
            if (!words.isEmpty()) {
                flavors.add(DataFlavor.stringFlavor);
            }
            return flavors.toArray(DataFlavor[]::new);
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return List.of(getTransferDataFlavors()).contains(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return flavor.equals(NOTES) ? marked : flavor.equals(DataFlavor.imageFlavor) ? image : words;
        }
    }

    // ---- drawing ----------------------------------------------------------------------------

    /** A picture, no wider than the page. Its file is read once and let go, so Windows can delete it. */
    private final class Picture implements Icon {

        private static final int GAP = 2;

        private final String name;
        private final ImageIcon image;

        Picture(String name) {
            this.name = name;
            byte[] data;
            try {
                data = Files.readAllBytes(desk.picture(name));
            } catch (IOException e) {
                data = new byte[0];
            }
            Image turned = Pictures.upright(data);
            image = new ImageIcon(turned != null ? turned : Toolkit.getDefaultToolkit().createImage(data));
        }

        private boolean missing() {
            return image.getIconWidth() <= 0 || image.getIconHeight() <= 0;
        }

        private String lost() {
            return "Can't show " + name;
        }

        private double scale() {
            int room = PageText.this.getWidth() - getInsets().left - getInsets().right - 2 * GAP - 2;
            return room > 0 && image.getIconWidth() > room ? (double) room / image.getIconWidth() : 1;
        }

        @Override
        public int getIconWidth() {
            return 2 * GAP + (missing() ? getFontMetrics(getFont()).stringWidth(lost()) + 8
                    : Math.max(1, (int) (image.getIconWidth() * scale())));
        }

        @Override
        public int getIconHeight() {
            return 2 * GAP + (missing() ? getFontMetrics(getFont()).getHeight() + 6
                    : Math.max(1, (int) (image.getIconHeight() * scale())));
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            int width = getIconWidth() - 2 * GAP;
            int height = getIconHeight() - 2 * GAP;
            if (missing()) {
                g.setColor(UIManager.getColor("Label.disabledForeground"));
                g.setFont(getFont());
                g.drawRect(x + GAP, y + GAP, width - 1, height - 1);
                g.drawString(lost(), x + GAP + 4, y + GAP + 3 + g.getFontMetrics().getAscent());
                return;
            }
            ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image.getImage(), x + GAP, y + GAP, width, height, PageText.this);   // which plays a GIF
            int start = getSelectionStart();
            if (start != getSelectionEnd() && isSelected()) {
                java.awt.Color tint = getSelectionColor();
                g.setColor(new java.awt.Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 110));
                g.fillRect(x + GAP, y + GAP, width, height);
                g.setColor(tint);
                g.drawRect(x + GAP, y + GAP, width - 1, height - 1);
            }
        }

        private boolean isSelected() {
            return places(getSelectionStart(), getSelectionEnd()).stream().anyMatch(i -> at(i) == this);
        }
    }
}
