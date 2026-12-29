package com.dframework.office.fx;

import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.Editor.Move;
import com.dframework.office.verba.PageLayout.Box;
import com.dframework.office.verba.PageStack;
import com.dframework.office.verba.PictureCache;
import com.dframework.office.verba.Pointer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ScrollBar;
import javafx.scene.image.Image;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodRequests;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.util.Duration;

/** The pages of one document, to read and write on. The canvas is only as large as what's showing. */
final class FxPageView extends Region {

    private static final Color SELECTED = Color.rgb(0x33, 0x80, 0xFF, 0.3);
    private static final Color HOLD = Color.rgb(0x1F, 0x6F, 0xEB);
    private static final Duration BLINK = Duration.millis(530);
    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    /** Where each document was scrolled to. */
    private final Map<Editor, Point2D> scrolled = new HashMap<>();
    private final Set<Editor> watched = new HashSet<>();
    private final Canvas canvas = new Canvas();
    final ScrollBar down = new ScrollBar();
    final ScrollBar across = new ScrollBar();
    private final PictureCache<Image> pictures = new PictureCache<>(FxFonts::image, Platform::runLater, this::requestLayout);
    private boolean lit;
    private final Timeline blink = new Timeline(new KeyFrame(BLINK, e -> {
        lit = !lit;
        requestLayout();
    }));
    private final Consumer<Integer> percentChanged;
    private Editor editor;
    private Pointer pointer;
    /** Percent, or 0 for as large as fits. */
    private int zoom;
    private String composing = "";
    private int drawnCaret = -1;
    private boolean reveal;
    private int percent;

    FxPageView(Editor first, Consumer<Clipped> dropped, Consumer<Integer> percentChanged) {
        this.percentChanged = percentChanged;
        setId("page");
        setFocusTraversable(true);
        setAccessibleRole(AccessibleRole.TEXT_AREA);
        setAccessibleText("Document");
        setStyle("-fx-background-color: rgba(128, 128, 128, 0.25);");
        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        down.setOrientation(Orientation.VERTICAL);
        down.setFocusTraversable(false);
        across.setFocusTraversable(false);
        getChildren().addAll(canvas, down, across);
        down.valueProperty().addListener(e -> requestLayout());
        across.valueProperty().addListener(e -> requestLayout());
        blink.setCycleCount(Timeline.INDEFINITE);
        focusedProperty().addListener((all, was, now) -> {
            lit = now;
            if (now) {
                blink.playFromStart();
            } else {
                blink.stop();
            }
            requestLayout();
        });
        setOnMousePressed(this::pressed);
        setOnMouseDragged(this::dragged);
        setOnMouseReleased(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                Point2D at = in(e.getX(), e.getY());
                pointer.release(stack());
                shape(at);
                requestLayout();
            }
        });
        setOnMouseMoved(e -> shape(in(e.getX(), e.getY())));
        setOnScroll(this::scrolled);
        setOnKeyPressed(this::key);
        setOnKeyTyped(this::typed);
        setOnInputMethodTextChanged(this::composed);
        setInputMethodRequests(new Requests());
        setOnDragOver(e -> {
            if (e.getDragboard().hasFiles() || e.getDragboard().hasString() || e.getDragboard().hasImage() || e.getDragboard().hasHtml()) {
                e.acceptTransferModes(TransferMode.COPY);   // a move could have the file manager delete them
                e.consume();
            }
        });
        setOnDragDropped(e -> {
            Clipped clipped = FxClips.read(e.getDragboard());
            Point2D at = in(e.getX(), e.getY());
            PageStack.At on = stack().at(at.getX(), at.getY());
            e.setDropCompleted(true);
            e.consume();
            // Later, so that a question doesn't hold up the program it came from.
            Platform.runLater(() -> {
                editor.click(on.page(), on.x(), on.y(), false);
                dropped.accept(clipped);
            });
        });
        show(first);
    }

    // ---- what's shown -----------------------------------------------------------------------

    void show(Editor now) {
        if (editor != null) {
            scrolled.put(editor, new Point2D(across.getValue(), down.getValue()));
        }
        editor = now;
        pointer = new Pointer(now);
        composing = "";
        if (watched.add(now)) {
            now.onChange(() -> {
                if (editor == now) {
                    changed();
                }
            });
        }
        drawnCaret = now.caret();
        Point2D was = scrolled.getOrDefault(now, Point2D.ZERO);
        measure();
        across.setValue(was.getX());
        down.setValue(was.getY());
        requestLayout();
    }

    void forget(Set<Editor> open) {
        watched.retainAll(open);
        scrolled.keySet().retainAll(open);
    }

    private void changed() {
        lit = isFocused();
        if (lit) {
            blink.playFromStart();
        }
        if (editor.caret() != drawnCaret || !editor.selected()) {
            drawnCaret = editor.caret();
            reveal = true;
        }
        notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
        notifyAccessibleAttributeChanged(AccessibleAttribute.SELECTION_START);
        notifyAccessibleAttributeChanged(AccessibleAttribute.SELECTION_END);
        requestLayout();
    }

    private double room() {
        return Math.max(1, getWidth() - down.prefWidth(-1));
    }

    PageStack stack() {
        double scale = zoom == 0 ? PageStack.fitting(editor.doc().page(), room()) : zoom / 100.0 * PageStack.FULL;
        return new PageStack(editor.layout(), scale, room());
    }

    int percent() {
        return (int) Math.round(stack().scale() / PageStack.FULL * 100);
    }

    /** @param now percent, or 0 for as large as fits */
    void zoom(int now) {
        zoom = now;
        reveal = true;
        requestLayout();
    }

    double shownHeight() {
        return Math.max(1, getHeight() - (across.isVisible() ? across.prefHeight(-1) : 0));
    }

    /** Sets the scroll bars to how large the document is. */
    private PageStack measure() {
        PageStack stack = stack();
        across.setVisible(stack.width() > room() + 1);
        range(down, stack.height(), shownHeight());
        range(across, stack.width(), room());
        return stack;
    }

    private static void range(ScrollBar bar, double all, double shown) {
        double most = Math.max(0, all - shown);
        bar.setMax(most);
        // The bar's own arithmetic: its thumb is visible / (max - min) of the track.
        bar.setVisibleAmount(all <= 0 ? 1 : most * Math.min(1, shown / all));
        bar.setUnitIncrement(40);
        bar.setBlockIncrement(Math.max(40, shown - 40));
        if (bar.getValue() > most) {
            bar.setValue(most);
        }
        bar.setDisable(most == 0);
    }

    private void reveal(PageStack stack) {
        Box caret = stack.shown(editor.cursor());
        into(down, caret.y() - 12, caret.y() + caret.height() + 12, shownHeight());
        into(across, caret.x() - 20, caret.x() + 20, room());
    }

    private static void into(ScrollBar bar, double from, double to, double shown) {
        double now = bar.getValue();
        double next = from < now ? from : to > now + shown ? to - shown : now;
        bar.setValue(Math.clamp(next, 0, bar.getMax()));
    }

    @Override
    protected void layoutChildren() {
        PageStack stack = measure();
        double thick = down.prefWidth(-1);
        double shown = shownHeight();
        down.resizeRelocate(getWidth() - thick, 0, thick, shown);
        across.resizeRelocate(0, getHeight() - across.prefHeight(-1), room(), across.prefHeight(-1));
        canvas.setWidth(room());
        canvas.setHeight(shown);
        if (reveal) {
            reveal = false;
            reveal(stack);
        }
        draw(stack);
        int now = percent();
        if (now != percent) {
            percent = now;
            percentChanged.accept(now);
        }
    }

    @Override
    protected double computePrefWidth(double height) {
        return 700;
    }

    @Override
    protected double computePrefHeight(double width) {
        return 500;
    }

    @Override
    protected double computeMinHeight(double width) {
        return 80;
    }

    // ---- drawing ----------------------------------------------------------------------------

    private double fine() {
        return getScene() == null || getScene().getWindow() == null ? 1 : getScene().getWindow().getRenderScaleY();
    }

    private void draw(PageStack stack) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double top = down.getValue();
        double left = across.getValue();
        double high = canvas.getHeight();
        double fine = stack.scale() * fine();
        int first = stack.page(top);
        int last = stack.page(top + high);
        pictures.near(stack.layout().pictures(Math.max(0, first - 1), last + 1), fine);
        g.clearRect(0, 0, canvas.getWidth(), high);
        g.save();
        g.translate(-left, -top);
        for (int page = first; page <= last; page++) {
            double x = stack.left();
            double y = stack.top(page);
            g.setFill(Color.rgb(0, 0, 0, 0.25));
            g.fillRect(x - 1, y - 1, stack.pageWidth() + 2, stack.pageHeight() + 2);
            g.setFill(Color.WHITE);   // as it will print, whatever the theme
            g.fillRect(x, y, stack.pageWidth(), stack.pageHeight());
            g.save();
            g.translate(x, y);
            g.scale(stack.scale(), stack.scale());
            double from = (top - y) / stack.scale();
            stack.layout().draw(page, from, from + high / stack.scale(), new CanvasPen(g, (data, wide, tall) -> pictures.at(data, wide * fine, tall * fine)));
            if (editor.selected() && editor.picture().isEmpty()) {
                g.setFill(SELECTED);
                stack.layout().selected(page, editor.from(), editor.to()).forEach(box -> fill(g, box));
            }
            g.restore();
            // Wipes what goes past the paper, such as a picture that's too wide. Clipping would be three times as slow.
            double end = x + stack.pageWidth() + 1;
            double bottom = y + stack.pageHeight() + 1;
            g.clearRect(left, y, Math.max(0, x - 1 - left), stack.pageHeight());
            g.clearRect(end, y, Math.max(0, left + canvas.getWidth() - end), stack.pageHeight());
            g.clearRect(left, bottom, canvas.getWidth(), PageStack.GAP);
        }
        pointer.picture(stack).ifPresent(box -> {
            Box now = pointer.outline().orElse(box);
            g.setStroke(HOLD);
            g.setLineWidth(1);
            g.strokeRect(now.x(), now.y(), now.width(), now.height());
            g.setFill(HOLD);
            Pointer.corners(now).forEach(corner -> fill(g, corner));
        });
        caret(g, stack);
        g.restore();
    }

    private void caret(GraphicsContext g, PageStack stack) {
        if (editor.selected() && composing.isEmpty()) {
            return;
        }
        Box caret = stack.shown(editor.cursor());
        if (!composing.isEmpty()) {
            Font font = Font.font(caret.height() * 0.8);
            javafx.scene.text.Text measured = new javafx.scene.text.Text(composing);
            measured.setFont(font);
            double wide = measured.getLayoutBounds().getWidth();
            g.setFill(Color.WHITE);
            g.fillRect(caret.x(), caret.y(), wide + 2, caret.height());
            g.setFill(Color.BLACK);
            g.setFont(font);
            g.fillText(composing, caret.x(), caret.y() + caret.height() * 0.8);
            g.fillRect(caret.x(), caret.y() + caret.height() - 1, wide, 1);
        } else if (lit) {
            g.setFill(Color.BLACK);
            g.fillRect(caret.x() - 0.5, caret.y(), Math.max(1.2, caret.height() / 14), caret.height());
        }
    }

    private static void fill(GraphicsContext g, Box box) {
        g.fillRect(box.x(), box.y(), box.width(), box.height());
    }

    // ---- the mouse --------------------------------------------------------------------------

    /** A place on the whole document, from one on what's showing. */
    private Point2D in(double x, double y) {
        return new Point2D(x + across.getValue(), y + down.getValue());
    }

    private void pressed(MouseEvent e) {
        requestFocus();
        Point2D at = in(e.getX(), e.getY());
        if (e.getButton() == MouseButton.SECONDARY || e.isPopupTrigger()) {
            pointer.menu(stack(), at.getX(), at.getY());
        } else if (e.getButton() == MouseButton.PRIMARY) {
            pointer.press(stack(), at.getX(), at.getY(), e.getClickCount(), e.isShiftDown());
        }
        requestLayout();
    }

    private void dragged(MouseEvent e) {
        if (e.getButton() == MouseButton.PRIMARY) {
            Point2D at = in(e.getX(), e.getY());
            pointer.drag(stack(), at.getX(), at.getY());
            into(down, at.getY(), at.getY() + 1, shownHeight());
            requestLayout();
        }
    }

    private void shape(Point2D at) {
        setCursor(switch (pointer.shape(stack(), at.getX(), at.getY())) {
            case TEXT -> Cursor.TEXT;
            case ARROW -> Cursor.DEFAULT;
            case PICTURE -> Cursor.HAND;
            case UP_AND_RIGHT -> Cursor.NE_RESIZE;
            case DOWN_AND_RIGHT -> Cursor.SE_RESIZE;
        });
    }

    private void scrolled(ScrollEvent e) {
        if (e.isShortcutDown()) {
            return;   // the screen around it zooms
        }
        down.setValue(Math.clamp(down.getValue() - e.getDeltaY(), 0, down.getMax()));
        across.setValue(Math.clamp(across.getValue() - e.getDeltaX(), 0, across.getMax()));
        e.consume();
    }

    // ---- the keys ---------------------------------------------------------------------------

    private void key(KeyEvent e) {
        boolean word = MAC ? e.isAltDown() : e.isControlDown();
        boolean ctrl = e.isShortcutDown();
        boolean none = !e.isControlDown() && !e.isAltDown() && !e.isMetaDown();
        Move move = move(e.getCode(), word, ctrl, none);
        if (move != null) {
            editor.move(move, e.isShiftDown(), shownHeight() / stack().scale());
            e.consume();
            return;
        }
        Runnable run = switch (e.getCode()) {
            case ENTER -> none ? e.isShiftDown() ? editor::line : editor::enter : null;
            case TAB -> none ? () -> editor.tab(e.isShiftDown()) : null;
            case BACK_SPACE -> none || word ? () -> editor.delete(false, word) : null;
            case DELETE -> (none || word) && !e.isShiftDown() ? () -> editor.delete(true, word) : null;
            default -> null;
        };
        if (run != null) {
            run.run();
            e.consume();
        }
    }

    private static Move move(KeyCode code, boolean word, boolean ctrl, boolean none) {
        if (MAC && ctrl) {
            return switch (code) {
                case LEFT -> Move.LINE_START;
                case RIGHT -> Move.LINE_END;
                case UP, HOME -> Move.START;
                case DOWN, END -> Move.END;
                default -> null;
            };
        }
        if (word) {
            return switch (code) {
                case LEFT, KP_LEFT -> Move.WORD_LEFT;
                case RIGHT, KP_RIGHT -> Move.WORD_RIGHT;
                case HOME -> ctrl ? Move.START : null;
                case END -> ctrl ? Move.END : null;
                default -> null;
            };
        }
        return !none ? null : switch (code) {
            case LEFT, KP_LEFT -> Move.LEFT;
            case RIGHT, KP_RIGHT -> Move.RIGHT;
            case UP, KP_UP -> Move.UP;
            case DOWN, KP_DOWN -> Move.DOWN;
            case HOME -> Move.LINE_START;
            case END -> Move.LINE_END;
            case PAGE_UP -> Move.SCREEN_UP;
            case PAGE_DOWN -> Move.SCREEN_DOWN;
            default -> null;
        };
    }

    private void typed(KeyEvent e) {
        String text = e.getCharacter();
        // AltGr, which types characters such as @ on many keyboards, comes as Ctrl and Alt. On a Mac, Option does.
        boolean types = !e.isMetaDown() && (e.isControlDown() == e.isAltDown() || MAC && !e.isControlDown());
        if (types && !text.isEmpty() && text.charAt(0) >= ' ' && text.charAt(0) != 0x7F) {
            editor.type(text);
            e.consume();
        }
    }

    // ---- input methods ----------------------------------------------------------------------

    private void composed(InputMethodEvent e) {
        StringBuilder still = new StringBuilder();
        for (InputMethodTextRun run : e.getComposed()) {
            still.append(run.getText());
        }
        composing = still.toString();
        if (!e.getCommitted().isEmpty()) {
            editor.type(e.getCommitted());
        }
        requestLayout();
        e.consume();
    }

    private final class Requests implements InputMethodRequests {

        @Override
        public Point2D getTextLocation(int offset) {
            Box caret = stack().shown(editor.cursor());
            Point2D at = localToScreen(caret.x() - across.getValue(), caret.y() + caret.height() - down.getValue());
            return at == null ? Point2D.ZERO : at;
        }

        @Override
        public int getLocationOffset(int x, int y) {
            return 0;
        }

        @Override
        public void cancelLatestCommittedText() {
            // What's typed is only taken back with undo.
        }

        @Override
        public String getSelectedText() {
            return editor.selected() ? editor.copied().text() : "";
        }
    }

    // ---- for screen readers -----------------------------------------------------------------

    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case TEXT -> editor.doc().text();
            case EDITABLE -> true;
            case SELECTION_START -> editor.from();
            case SELECTION_END -> editor.to();
            case CARET_OFFSET -> editor.caret();
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }
}
