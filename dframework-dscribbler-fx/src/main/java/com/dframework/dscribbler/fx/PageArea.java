package com.dframework.dscribbler.fx;

import com.dframework.dscribbler.NotesDesk;
import com.dframework.dscribbler.Pictures;
import com.dframework.dscribbler.Pictures.Piece;
import com.dframework.fx.menu.DContextMenu;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.StackPane;
import org.fxmisc.richtext.CharacterHit;
import org.fxmisc.richtext.GenericStyledArea;
import org.fxmisc.richtext.TextExt;
import org.fxmisc.richtext.model.ReadOnlyStyledDocument;
import org.fxmisc.richtext.model.SegmentOpsBase;
import org.fxmisc.richtext.model.StyledDocument;
import org.fxmisc.richtext.model.TextOps;

/**
 * The page's text, with its pictures in it. {@link #text()} and {@link #text(String)} use the page file's text, with a
 * marker for each picture; in the area each picture is one character, so the keys treat it as one. Nothing has a
 * style: the "true"s fill the places where RichTextFX keeps one.
 */
final class PageArea extends GenericStyledArea<Boolean, Piece, Boolean> {

    /** Text with markers, copied from a page: only DScribbler reads it. */
    static final DataFormat NOTES = format("application/x-dscribbler-notes");

    private static final TextOps<Piece, Boolean> OPS = new PieceOps();

    private final NotesDesk desk;
    private final Map<String, Image> images = new HashMap<>();
    private boolean asking = true;
    private ContextMenu showing;

    /** Asks before this many pictures are removed. */
    IntPredicate confirm = count -> true;

    /** Told why a paste didn't work. */
    Consumer<String> problem = message -> { };

    PageArea(NotesDesk desk) {
        this(desk, new Drawing());
    }

    private PageArea(NotesDesk desk, Drawing drawing) {
        super(true, (flow, style) -> { }, true, OPS, segment -> drawing.draw(segment.getSegment()));
        this.desk = desk;
        drawing.area = this;
        setWrapText(true);
        getStyleClass().add("dscribbler-page");
        getStylesheets().add(PageArea.class.getResource("page.css").toExternalForm());
        setPadding(new Insets(6, 8, 6, 8));
        setOnContextMenuRequested(this::openMenu);
    }

    private static DataFormat format(String type) {
        DataFormat known = DataFormat.lookupMimeType(type);
        return known == null ? new DataFormat(type) : known;
    }

    // ---- the page file's text ---------------------------------------------------------------

    /** The text, with a marker for each picture. */
    String text() {
        return marked(getDocument());
    }

    /** Replaces everything, asking nothing, and forgets what could be undone. */
    void text(String marked) {
        images.clear();
        quietly(() -> replace(0, getLength(), made(marked)));
        getUndoManager().forgetHistory();
    }

    /** Puts text and its pictures where the cursor is, in place of what's selected. */
    void insert(String marked) {
        IndexRange at = getSelection();
        replace(at.getStart(), at.getEnd(), made(marked));
    }

    private StyledDocument<Boolean, Piece, Boolean> made(String marked) {
        ReadOnlyStyledDocument<Boolean, Piece, Boolean> all =
                ReadOnlyStyledDocument.fromString("", true, true, OPS);
        for (Piece piece : desk.pieces(marked)) {
            all = all.concat(piece.picture() == null
                    ? ReadOnlyStyledDocument.fromString(piece.text(), true, true, OPS)
                    : ReadOnlyStyledDocument.fromSegment(piece, true, true, OPS));
        }
        return all;
    }

    private static String marked(StyledDocument<Boolean, Piece, Boolean> doc) {
        return doc.getParagraphs().stream().map(p -> p.getSegments().stream()
                        .map(s -> s.picture() == null ? s.text() : Pictures.marker(s.picture())).collect(Collectors.joining()))
                .collect(Collectors.joining("\n"));
    }

    private static List<String> pictures(StyledDocument<Boolean, Piece, Boolean> doc) {
        return doc.getParagraphs().stream().flatMap(p -> p.getSegments().stream())
                .map(Piece::picture).filter(Objects::nonNull).toList();
    }

    /** Every change comes through here. It asks before one that takes a picture with it. */
    @Override
    public void replace(int start, int end, StyledDocument<Boolean, Piece, Boolean> with) {
        int count = asking && end > start ? pictures(subDocument(start, end)).size() : 0;
        if (count > 0 && !confirm.test(count)) {
            return;
        }
        boolean step = asking && (count > 0 || !pictures(with).isEmpty());
        if (step) {
            getUndoManager().preventMerge();   // a picture coming or going is a step of its own to undo
        }
        super.replace(start, end, with);
        if (step) {
            getUndoManager().preventMerge();
        }
    }

    private void quietly(Runnable work) {
        boolean was = asking;
        asking = false;
        try {
            work.run();
        } finally {
            asking = was;
        }
    }

    @Override
    public void undo() {
        quietly(super::undo);
    }

    @Override
    public void redo() {
        quietly(super::redo);
    }

    // ---- the clipboard ----------------------------------------------------------------------

    @Override
    public void copy() {
        if (getSelection().getLength() > 0) {
            Clipboard.getSystemClipboard().setContent(copied());
        }
    }

    /** What copying puts on the clipboard: all of it for DScribbler, the words or the picture for other programs. */
    ClipboardContent copied() {
        IndexRange at = getSelection();
        var chosen = subDocument(at.getStart(), at.getEnd());
        List<String> pictures = pictures(chosen);
        ClipboardContent content = new ClipboardContent();
        if (pictures.isEmpty()) {
            content.putString(chosen.getText());
        } else {
            content.put(NOTES, marked(chosen));
            String words = desk.pieces(marked(chosen)).stream().filter(p -> p.text() != null)
                    .map(Piece::text).collect(Collectors.joining());
            if (!words.isEmpty()) {
                content.putString(words);
            } else if (pictures.size() == 1 && image(pictures.getFirst()) != null) {
                content.putImage(image(pictures.getFirst()));
            }
        }
        return content;
    }

    @Override
    public void cut() {
        copy();
        IndexRange at = getSelection();
        deleteText(at.getStart(), at.getEnd());
    }

    @Override
    public void paste() {
        Clipboard clipboard = Clipboard.getSystemClipboard();
        ClipboardContent content = new ClipboardContent();
        for (DataFormat format : List.of(NOTES, DataFormat.FILES, DataFormat.PLAIN_TEXT, DataFormat.IMAGE)) {
            if (clipboard.hasContent(format) && clipboard.getContent(format) != null) {
                content.put(format, clipboard.getContent(format));
            }
        }
        paste(content);
    }

    void paste(ClipboardContent content) {
        try {
            take(content);
            requestFollowCaret();
        } catch (IOException e) {
            problem.accept(e.getMessage());
        }
    }

    private void take(ClipboardContent from) throws IOException {
        if (from.containsKey(NOTES)) {
            insert(desk.adopt((String) from.get(NOTES)));
            return;
        }
        if (from.hasFiles()) {
            insert(desk.addPictures(from.getFiles().stream().map(File::toPath).toList()));
            return;
        }
        if (Pictures.pasteText(from.getString(), from.hasImage())) {
            replaceSelection(from.getString().replace("\r\n", "\n").replace('\r', '\n'));
        } else if (from.hasImage()) {
            Image image = from.getImage();
            if (image == null || image.isError() || image.getPixelReader() == null) {
                throw new IOException("The picture on the clipboard can't be read.");
            }
            int width = (int) image.getWidth();
            int height = (int) image.getHeight();
            int[] pixels = new int[width * height];
            image.getPixelReader().getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
            insert(desk.addPicture(Pictures.png(width, height, pixels)));
        }
    }

    // ---- the right-click menu ---------------------------------------------------------------

    private void openMenu(ContextMenuEvent e) {
        e.consume();
        if (isDisabled()) {
            return;
        }
        requestFocus();
        int picture = -1;
        if (!e.isKeyboardTrigger()) {
            CharacterHit hit = hit(e.getX(), e.getY());
            IndexRange chosen = getSelection();
            if (hit.getInsertionIndex() < chosen.getStart() || hit.getInsertionIndex() > chosen.getEnd()) {
                moveTo(hit.getInsertionIndex());
            }
            picture = onPicture(e.getTarget()) ? hit.getCharacterIndex().orElse(-1) : -1;
        }
        ContextMenu menu = menu(picture);
        if (showing != null) {
            showing.hide();
        }
        showing = menu;
        double x = e.getScreenX();
        double y = e.getScreenY();
        if (e.isKeyboardTrigger() && getCaretBounds().isPresent()) {
            x = getCaretBounds().get().getMinX();
            y = getCaretBounds().get().getMaxY();
        }
        menu.show(getScene().getRoot(), x, y);
    }

    /** DFramework's menu, whose editing items know only JavaFX's own text boxes, working on this one. */
    ContextMenu menu(int picture) {
        ContextMenu menu = DContextMenu.of(this).map(m -> m.menuFor(this)).orElseGet(() -> {
            ContextMenu plain = new ContextMenu();
            for (String name : List.of(DContextMenu.COPY, DContextMenu.CUT, DContextMenu.PASTE, DContextMenu.SELECT_ALL)) {
                MenuItem item = new MenuItem(name);
                item.setId(name);
                plain.getItems().add(item);
            }
            return plain;
        });
        boolean selected = getSelection().getLength() > 0;
        int after = 0;
        for (MenuItem item : menu.getItems()) {
            String id = item.getId() == null ? "" : item.getId();
            switch (id) {
                case DContextMenu.COPY -> use(item, selected, this::copy);
                case DContextMenu.CUT -> use(item, selected, this::cut);
                case DContextMenu.PASTE -> use(item, true, this::paste);
                case DContextMenu.SELECT_ALL -> {
                    use(item, getLength() > 0, this::selectAll);
                    after = menu.getItems().indexOf(item) + 1;
                }
                default -> { }
            }
        }
        List<MenuItem> more = new ArrayList<>(List.of(new SeparatorMenuItem(),
                use(new MenuItem(DContextMenu.UNDO), isUndoAvailable(), this::undo),
                use(new MenuItem(DContextMenu.REDO), isRedoAvailable(), this::redo)));
        if (picture >= 0) {
            more.add(new SeparatorMenuItem());
            more.add(use(new MenuItem("Remove picture\u2026"), true, () -> deleteText(picture, picture + 1)));
        }
        menu.getItems().addAll(after, more);
        return menu;
    }

    private static MenuItem use(MenuItem item, boolean enabled, Runnable action) {
        item.setDisable(!enabled);
        item.setOnAction(e -> action.run());
        return item;
    }

    private static boolean onPicture(Object target) {
        for (Node n = target instanceof Node node ? node : null; n != null; n = n.getParent()) {
            if (n.getStyleClass().contains("dscribbler-picture")) {
                return true;
            }
        }
        return false;
    }

    // ---- drawing ----------------------------------------------------------------------------

    /** The picture, read once and its file let go; {@code null} if it can't be read. */
    private Image image(String name) {
        return images.computeIfAbsent(name, n -> {
            try {
                byte[] data = Files.readAllBytes(desk.picture(n));
                BufferedImage turned = Pictures.upright(data);
                if (turned != null) {
                    int width = turned.getWidth();
                    int height = turned.getHeight();
                    WritableImage upright = new WritableImage(width, height);
                    upright.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(),
                            turned.getRGB(0, 0, width, height, null, 0, width), 0, width);
                    return upright;
                }
                Image image = new Image(new ByteArrayInputStream(data));
                return image.isError() ? null : image;
            } catch (IOException e) {
                return null;
            }
        });
    }

    /** Draws a run of text or a picture. An animated GIF plays: JavaFX's {@link Image} does that. */
    private static final class Drawing {

        private PageArea area;

        Node draw(Piece segment) {
            if (segment.picture() == null) {
                TextExt text = new TextExt(segment.text());
                text.setTextOrigin(VPos.TOP);
                text.getStyleClass().add("text");
                return text;
            }
            Image image = area.image(segment.picture());
            StackPane box = new StackPane();
            box.getStyleClass().add("dscribbler-picture");
            box.setPadding(new Insets(2));
            if (image == null) {
                Label lost = new Label("Can't show " + segment.picture());
                lost.setStyle("-fx-border-color: gray; -fx-padding: 2 4 2 4; -fx-opacity: 0.7;");
                box.getChildren().add(lost);
            } else {
                ImageView view = new ImageView(image);
                view.setPreserveRatio(true);
                view.setSmooth(true);
                view.fitWidthProperty().bind(Bindings.createDoubleBinding(
                        () -> Math.max(1, Math.min(image.getWidth(), area.getWidth() - 40)), area.widthProperty()));
                box.getChildren().add(view);
            }
            box.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && !area.isDisabled()) {
                    Point2D at = area.sceneToLocal(e.getSceneX(), e.getSceneY());
                    area.hit(at.getX(), at.getY()).getCharacterIndex().ifPresent(i -> area.selectRange(i, i + 1));
                }
            });
            return box;
        }
    }

    /** Text as it is, and a picture as one character that can't be cut in two or joined to another. */
    private static final class PieceOps extends SegmentOpsBase<Piece, Boolean> implements TextOps<Piece, Boolean> {

        PieceOps() {
            super(new Piece("", null));   // the only empty piece: undo compares them
        }

        @Override
        public Piece create(String text) {
            return new Piece(text, null);
        }

        @Override
        public int length(Piece piece) {
            return piece.picture() == null ? piece.text().length() : 1;
        }

        @Override
        public char realCharAt(Piece piece, int index) {
            return realGetText(piece).charAt(index);
        }

        @Override
        public String realGetText(Piece piece) {
            return piece.picture() == null ? piece.text() : String.valueOf(Pictures.PLACE);
        }

        @Override
        public Piece realSubSequence(Piece piece, int start, int end) {
            return start == end ? createEmptySeg() : piece.picture() == null ? create(piece.text().substring(start, end))
                    : piece;
        }

        @Override
        public Optional<Piece> joinSeg(Piece a, Piece b) {
            return a.picture() == null && b.picture() == null ? Optional.of(create(a.text() + b.text()))
                    : Optional.empty();
        }

        @Override
        public Optional<Boolean> joinStyle(Boolean a, Boolean b) {
            return Optional.of(a);
        }
    }
}
