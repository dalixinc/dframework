package com.dframework.office.fx;

import com.dframework.fx.FxIcons;
import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookEditor;
import com.dframework.office.numeri.BookEditor.Move;
import com.dframework.office.numeri.GridDraw;
import com.dframework.office.numeri.Pointing;
import com.dframework.office.numeri.Sheet;
import com.dframework.office.numeri.Sight;
import com.dframework.office.numeri.Sight.Box;
import com.dframework.office.numeri.Sight.Hit;
import com.dframework.office.numeri.Sight.On;
import com.dframework.office.numeri.Sight.Pane;
import com.dframework.office.verba.PageStack;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodRequests;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

/** A sheet's cells, with their headings, and what's typed in them. The sheet is white in every theme, as it is on paper. */
final class FxGridView extends Region {

    private static final Color SELECTED = Color.rgb(0x1F, 0x6F, 0xD6, 0.18);
    private static final Color ROUND = Color.rgb(0x1F, 0x6F, 0xD6);
    private static final Color EDGE = Color.grayRgb(0x80);
    /** A notch of the wheel is 40, and goes three rows. */
    private static final double WHEEL = 1.5;

    /** How what's typed got there. It decides what the arrow keys do. */
    private enum Typing {
        NONE,
        /** By typing over a cell. An arrow finishes it. */
        OVER,
        /** By F2, a double click or the formula bar. An arrow moves the cursor. */
        WITHIN
    }

    private final BookDesk desk;
    private final Canvas canvas = new Canvas();
    final ScrollBar across = new ScrollBar();
    final ScrollBar down = new ScrollBar();
    /** What's typed over the cell. The formula bar has the same words. */
    final TextField typing = new TextField();
    final TextField formula;
    /** How far each sheet is scrolled across and down, in points. */
    private final Map<BookEditor, Map<String, double[]>> scrolled = new WeakHashMap<>();
    private Typing how = Typing.NONE;
    /** Where what's being typed goes, which can be on another sheet than the one that's shown. */
    private BookEditor home;
    private int homeSheet;
    private int homeRow;
    private int homeColumn;
    private final Pointing pointing = new Pointing();
    private int zoom = 100;
    private boolean setting;
    // What the mouse is doing
    private Hit from;
    private double pressedAt;
    private double sizeWas;
    private boolean points;

    /** @param dropped what to do with files that are dropped here */
    FxGridView(BookDesk desk, TextField formula, Consumer<List<File>> dropped) {
        this.desk = desk;
        this.formula = formula;
        setId("cells");
        setFocusTraversable(true);
        setAccessibleRole(AccessibleRole.TEXT);
        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        typing.setManaged(false);
        typing.setVisible(false);
        typing.setFocusTraversable(false);
        typing.setId("typing");
        typing.setAccessibleText("What's in the cell");
        typing.textProperty().bindBidirectional(formula.textProperty());
        typing.textProperty().addListener((all, was, now) -> {
            if (how != Typing.NONE) {
                placeTyping(sight());
            }
        });
        down.setOrientation(Orientation.VERTICAL);
        for (ScrollBar bar : List.of(across, down)) {
            bar.setFocusTraversable(false);
            bar.valueProperty().addListener(e -> {
                if (!setting) {
                    place()[0] = across.getValue();
                    place()[1] = down.getValue();
                    refresh();
                }
            });
        }
        getChildren().addAll(canvas, across, down, typing);
        typingKeys(typing);
        typingKeys(formula);
        formula.focusedProperty().addListener((all, was, now) -> {
            if (now && how == Typing.NONE) {
                begin(null, Typing.WITHIN, false);
            }
        });
        FxIcons.onChange(this::requestLayout);
        widthProperty().addListener(e -> refresh());
        heightProperty().addListener(e -> refresh());
        setOnKeyPressed(this::key);
        setOnKeyTyped(this::typed);
        setOnInputMethodTextChanged(this::composed);
        setInputMethodRequests(new Requests());
        setOnMousePressed(this::pressed);
        setOnMouseDragged(this::dragged);
        setOnMouseReleased(this::released);
        setOnMouseMoved(e -> setCursor(switch (sight().at(e.getX(), e.getY()).on()) {
            case COLUMN_EDGE -> Cursor.H_RESIZE;
            case ROW_EDGE -> Cursor.V_RESIZE;
            default -> Cursor.DEFAULT;
        }));
        setOnScroll(this::wheel);
        setOnDragOver(e -> {
            if (e.getDragboard().hasFiles()) {
                e.acceptTransferModes(TransferMode.COPY);
                e.consume();
            }
        });
        setOnDragDropped(e -> {
            List<File> files = List.copyOf(e.getDragboard().getFiles());
            e.setDropCompleted(true);
            e.consume();
            // Later, so that a question doesn't hold up the program they came from.
            Platform.runLater(() -> dropped.accept(files));
        });
    }

    private BookEditor editor() {
        return desk.shown().editor();
    }

    double scale() {
        return zoom / 100.0 * PageStack.FULL;
    }

    int percent() {
        return zoom;
    }

    void zoom(int percent) {
        zoom = percent;
        refresh();
        reveal();
    }

    // ---- where it's scrolled to -------------------------------------------------------------

    private double[] place() {
        return scrolled.computeIfAbsent(editor(), each -> new HashMap<>()).computeIfAbsent(editor().shown().name(), each -> new double[2]);
    }

    private double cellsWide() {
        return Math.max(0, getWidth() - down.prefWidth(-1));
    }

    private double cellsHigh() {
        return Math.max(0, getHeight() - across.prefHeight(-1));
    }

    Sight sight() {
        double[] at = place();
        return Sight.of(editor().shown(), scale(), cellsWide(), cellsHigh(), at[0], at[1]).scrolled(at[0], at[1]);
    }

    private void scrollTo(Sight sight) {
        place()[0] = sight.left();
        place()[1] = sight.top();
        refresh();
    }

    /** Scrolls to the corner that moves. */
    void reveal() {
        if (cellsWide() > 0) {
            scrollTo(sight().showing(editor().toRow(), editor().toColumn()));
        }
    }

    /** Shows what's there now. */
    void refresh() {
        Sight sight = sight();
        setting = true;
        set(across, sight.left(), sight.seen(false), sight.longest(false), Sheet.USUAL_WIDTH);
        set(down, sight.top(), sight.seen(true), sight.longest(true), Sheet.USUAL_HEIGHT);
        setting = false;
        BookEditor editor = editor();
        if (how == Typing.NONE) {
            formula.setText(editor.editing());
            formula.positionCaret(0);
        } else {
            placeTyping(sight);
        }
        setAccessibleText(Area.name(editor.row(), editor.column()) + " " + editor.book().shown(editor.sheet(), editor.row(), editor.column(), editor.marks()));
        requestLayout();
    }

    private static void set(ScrollBar bar, double at, double seen, double longest, double step) {
        double all = Math.max(longest, at + seen);
        double most = Math.max(0, all - seen);
        bar.setMax(most);
        bar.setVisibleAmount(all == 0 ? 0 : most * seen / all);
        bar.setValue(at);
        bar.setUnitIncrement(step);
        bar.setBlockIncrement(Math.max(step, seen - step));
    }

    // ---- typing -----------------------------------------------------------------------------

    boolean typing() {
        return how != Typing.NONE;
    }

    /** Starts typing in the cell, with what's in it there to be changed. */
    void edit() {
        begin(null, Typing.WITHIN, true);
    }

    private void begin(String words, Typing now, boolean inCell) {
        BookEditor editor = editor();
        home = editor;
        homeSheet = editor.sheet();
        homeRow = editor.row();
        homeColumn = editor.column();
        String first = words == null ? editor.editing() : words;
        pointing.stop();
        scrollTo(sight().showing(homeRow, homeColumn));
        how = now;
        if (!typing.getText().equals(first)) {
            typing.setText(first);
        }
        typing.setStyle("-fx-font-size: " + GridDraw.SIZE * scale() + "px; -fx-text-fill: black; -fx-background-color: #1F6FD6, white; -fx-background-insets: 0, 2;"
                + " -fx-background-radius: 0; -fx-border-width: 0; -fx-padding: 0 3 0 3; -fx-effect: null;");
        placeTyping(sight());
        if (inCell) {
            typing.requestFocus();
            typing.positionCaret(typing.getLength());
        }
    }

    private void placeTyping(Sight sight) {
        Box box = home == editor() && homeSheet == editor().sheet() ? sight.cell(homeRow, homeColumn) : null;
        if (box == null) {
            if (typing.isFocused()) {
                int caret = typing.getCaretPosition();
                formula.requestFocus();   // it goes on there, as the cell is out of sight
                formula.positionCaret(caret);
            }
            typing.setVisible(false);
            return;
        }
        Text measure = new Text(typing.getText());
        measure.setFont(Font.font(GridDraw.SIZE * scale()));
        double wide = measure.getLayoutBounds().getWidth() + 16;
        double x = Math.round(box.x()) - 1;
        typing.resizeRelocate(x, Math.round(box.y()) - 1, Math.max(box.wide() + 2, Math.min(wide, cellsWide() - x)), box.high() + 2);
        typing.setVisible(true);
    }

    /** Puts what's typed in its cell. Answers whether there's nothing left to put right. */
    boolean finish() {
        if (how == Typing.NONE) {
            return true;
        }
        String words = typing.getText();
        goHome();
        // What asks takes the focus, which mustn't start this again.
        Typing was = how;
        how = Typing.NONE;
        if (desk.type(words)) {
            end();
            return true;
        }
        how = was;
        typing.setText(words);
        refresh();
        typing.requestFocus();
        typing.positionCaret(words.length());
        return false;
    }

    /** Leaves the cell as it was. */
    void cancel() {
        if (how != Typing.NONE) {
            goHome();
            end();
        }
    }

    private void goHome() {
        editor().showSheet(homeSheet);
        if (editor().row() != homeRow || editor().column() != homeColumn) {
            editor().select(homeRow, homeColumn, false);
        }
    }

    private void end() {
        how = Typing.NONE;
        home = null;
        pointing.stop();
        requestFocus();
        typing.setVisible(false);
        refresh();
    }

    private void typingKeys(TextField field) {
        field.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            Move move = arrow(e.getCode());
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.TAB && !e.isShortcutDown()) {
                e.consume();
                if (finish()) {
                    editor().next(e.getCode() == KeyCode.TAB, e.isShiftDown());
                    reveal();
                }
            } else if (e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                cancel();
            } else if (move != null && how == Typing.OVER && !e.isShiftDown() && !e.isControlDown() && !e.isAltDown() && !e.isMetaDown()) {
                e.consume();
                if (finish()) {
                    editor().move(move, false);
                    reveal();
                }
            }
        });
    }

    /** Whether another sheet can be looked at, to point at its cells, before what's typed is finished. */
    boolean canPointElsewhere() {
        return how != Typing.NONE && home == editor() && typing.getText().startsWith("=");
    }

    private static Move arrow(KeyCode code) {
        return switch (code) {
            case UP, KP_UP -> Move.UP;
            case DOWN, KP_DOWN -> Move.DOWN;
            case LEFT, KP_LEFT -> Move.LEFT;
            case RIGHT, KP_RIGHT -> Move.RIGHT;
            default -> null;
        };
    }

    private void key(KeyEvent e) {
        boolean more = e.isShiftDown();
        boolean far = e.isShortcutDown();
        Move move = arrow(e.getCode());
        if (e.isAltDown() || how != Typing.NONE) {
            return;
        }
        if (move != null) {
            editor().move(!far ? move : switch (move) {
                case UP -> Move.FAR_UP;
                case DOWN -> Move.FAR_DOWN;
                case LEFT -> Move.FAR_LEFT;
                default -> Move.FAR_RIGHT;
            }, more);
        } else if (e.getCode() == KeyCode.HOME) {
            editor().home(far, more);
        } else if (e.getCode() == KeyCode.END && far) {
            editor().end(more);
        } else if ((e.getCode() == KeyCode.PAGE_UP || e.getCode() == KeyCode.PAGE_DOWN) && !far) {
            editor().movePage(e.getCode() == KeyCode.PAGE_UP ? -sight().screen() : sight().screen(), more);
        } else if ((e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.TAB) && !far) {
            editor().next(e.getCode() == KeyCode.TAB, more);
        } else if (e.getCode() == KeyCode.SPACE && e.isControlDown()) {
            editor().selectColumns(editor().column(), false);
        } else if (e.getCode() == KeyCode.ESCAPE) {
            editor().letGo();
        } else {
            return;
        }
        e.consume();
        reveal();
    }

    private void typed(KeyEvent e) {
        boolean command = (e.isControlDown() || e.isMetaDown()) && !e.isAltDown();
        String words = e.getCharacter();
        if (!command && !words.isEmpty() && words.charAt(0) >= ' ' && words.charAt(0) != 127 && how == Typing.NONE) {
            e.consume();
            begin(words, Typing.OVER, true);
        }
    }

    /** Letters that take more than one key to write. */
    private void composed(InputMethodEvent e) {
        if (!e.getCommitted().isEmpty() && how == Typing.NONE) {
            e.consume();
            begin(e.getCommitted(), Typing.OVER, true);
        }
    }

    /** Where the letters go. */
    private final class Requests implements InputMethodRequests {

        @Override
        public Point2D getTextLocation(int offset) {
            Box box = sight().cell(editor().row(), editor().column());
            Point2D at = box == null ? localToScreen(0, 0) : localToScreen(box.x(), box.y() + box.high());
            return at == null ? Point2D.ZERO : at;
        }

        @Override
        public int getLocationOffset(int x, int y) {
            return 0;
        }

        @Override
        public void cancelLatestCommittedText() {
            // Nothing is kept until it's finished.
        }

        @Override
        public String getSelectedText() {
            return "";
        }
    }

    // ---- the mouse --------------------------------------------------------------------------

    private TextField typedIn() {
        return formula.isFocused() ? formula : typing;
    }

    private static void put(TextField field, Pointing.Text text) {
        field.setText(text.words());
        field.positionCaret(text.caret());
    }

    private void pressed(MouseEvent e) {
        Sight sight = sight();
        Hit hit = sight.at(e.getX(), e.getY());
        from = null;
        points = false;
        if (e.getButton() == MouseButton.SECONDARY) {
            if (finish() && !within(hit)) {
                select(hit, false);
            }
            requestFocus();
            return;
        }
        if (e.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (hit.on() == On.CELL && canPointElsewhere()) {
            TextField at = typedIn();
            String sheet = editor().sheet() == homeSheet ? null : editor().shown().name();
            Pointing.Text text = pointing.start(new Pointing.Text(at.getText(), at.getCaretPosition()), sheet, hit.row(), hit.column());
            if (text != null) {
                put(at, text);
                from = hit;
                points = true;
                return;
            }
        }
        if (!finish()) {
            return;
        }
        requestFocus();
        from = hit;
        if (hit.on() == On.COLUMN_EDGE || hit.on() == On.ROW_EDGE) {
            pressedAt = hit.on() == On.COLUMN_EDGE ? e.getX() : e.getY();
            sizeWas = hit.on() == On.COLUMN_EDGE ? sight.columns().size(hit.column()) : sight.rows().size(hit.row());
            if (e.getClickCount() == 2) {
                from = null;
                if (hit.on() == On.COLUMN_EDGE) {
                    boolean all = editor().area().wholeColumns() && editor().area().contains(0, hit.column());
                    editor().fit(all ? editor().area().left() : hit.column(), all ? editor().area().right() : hit.column());
                } else {
                    editor().height(hit.row(), hit.row(), null);
                }
            }
        } else if (e.getClickCount() == 2 && hit.on() == On.CELL) {
            from = null;
            edit();
        } else {
            select(hit, e.isShiftDown());
        }
    }

    private boolean within(Hit hit) {
        Area area = editor().area();
        return switch (hit.on()) {
            case CELL -> area.contains(hit.row(), hit.column());
            case ROW, ROW_EDGE -> area.wholeRows() && area.contains(hit.row(), 0);
            case COLUMN, COLUMN_EDGE -> area.wholeColumns() && area.contains(0, hit.column());
            case CORNER -> area.wholeRows() && area.wholeColumns();
        };
    }

    private void select(Hit hit, boolean more) {
        switch (hit.on()) {
            case CELL -> editor().select(hit.row(), hit.column(), more);
            case ROW, ROW_EDGE -> editor().selectRows(hit.row(), more);
            case COLUMN, COLUMN_EDGE -> editor().selectColumns(hit.column(), more);
            case CORNER -> editor().selectAll();
        }
    }

    private void dragged(MouseEvent e) {
        if (from == null || e.getButton() != MouseButton.PRIMARY) {
            return;
        }
        Hit to = sight().nearest(e.getX(), e.getY());
        if (points) {
            put(typedIn(), pointing.drag(to.row(), to.column()));
            return;
        }
        switch (from.on()) {
            case CELL -> {
                editor().select(to.row(), to.column(), true);
                reveal();
            }
            case ROW -> editor().selectRows(to.row(), true);
            case COLUMN -> editor().selectColumns(to.column(), true);
            default -> {
                // The edge is moved when it's let go, as one change.
            }
        }
    }

    private void released(MouseEvent e) {
        if (from == null) {
            return;
        }
        BookEditor editor = editor();
        Area area = editor.area();
        double moved = ((from.on() == On.COLUMN_EDGE ? e.getX() : e.getY()) - pressedAt) / scale();
        if (from.on() == On.COLUMN_EDGE && Math.abs(moved) > 0.5) {
            boolean all = area.wholeColumns() && area.contains(0, from.column());
            editor.width(all ? area.left() : from.column(), all ? area.right() : from.column(), sizeWas + moved);
        } else if (from.on() == On.ROW_EDGE && Math.abs(moved) > 0.5) {
            boolean all = area.wholeRows() && area.contains(from.row(), 0);
            editor.height(all ? area.top() : from.row(), all ? area.bottom() : from.row(), sizeWas + moved);
        }
        from = null;
    }

    private void wheel(ScrollEvent e) {
        if (!e.isShortcutDown()) {
            e.consume();
            Sight sight = sight();
            scrollTo(sight.scrolled(sight.left() - e.getDeltaX() * WHEEL / scale(), sight.top() - e.getDeltaY() * WHEEL / scale()));
        }
    }

    // ---- drawing ----------------------------------------------------------------------------

    @Override
    protected void layoutChildren() {
        double wide = cellsWide();
        double high = cellsHigh();
        down.resizeRelocate(wide, 0, getWidth() - wide, high);
        across.resizeRelocate(0, high, wide, getHeight() - high);
        canvas.setWidth(wide);
        canvas.setHeight(high);
        if (wide > 0 && high > 0) {
            draw(canvas.getGraphicsContext2D(), wide, high);
        }
    }

    private void draw(GraphicsContext g, double wide, double high) {
        g.setFill(Color.WHITE);
        g.fillRect(0, 0, wide, high);
        Sight sight = sight();
        BookEditor editor = editor();
        GridDraw draw = new GridDraw(editor.book(), editor.sheet(), editor.marks());
        for (Pane pane : sight.panes()) {
            g.save();
            clip(g, pane.box());
            g.translate(pane.x(), pane.y());
            g.scale(sight.scale(), sight.scale());
            draw.draw(pane.area(), true, new CanvasPen(g, (data, w, h) -> null));
            g.restore();
            g.save();
            clip(g, pane.box());
            selected(g, sight, pane, editor);
            g.restore();
        }
        headings(g, sight, editor, wide, high);
    }

    private static void clip(GraphicsContext g, Box box) {
        g.beginPath();
        double x = Math.round(box.x());   // whole pixels, as JavaFX is several times slower with parts of them
        double y = Math.round(box.y());
        g.rect(x, y, Math.round(box.x() + box.wide()) - x, Math.round(box.y() + box.high()) - y);
        g.clip();
    }

    private void selected(GraphicsContext g, Sight sight, Pane pane, BookEditor editor) {
        Area area = editor.area();
        Area holding = editor.holding();
        if (area.meets(pane.area())) {
            Box box = seen(sight.box(pane, area));
            if (area.size() > 1) {
                Box hole = sight.box(pane, Area.of(editor.row(), editor.column()));
                // Everything but the cell that's typed in, as four strips round it.
                double left = Math.clamp(hole.x(), box.x(), box.x() + box.wide());
                double right = Math.clamp(hole.x() + hole.wide(), box.x(), box.x() + box.wide());
                double top = Math.clamp(hole.y(), box.y(), box.y() + box.high());
                double bottom = Math.clamp(hole.y() + hole.high(), box.y(), box.y() + box.high());
                g.setFill(SELECTED);
                g.fillRect(box.x(), box.y(), box.wide(), top - box.y());
                g.fillRect(box.x(), bottom, box.wide(), box.y() + box.high() - bottom);
                g.fillRect(box.x(), top, left - box.x(), bottom - top);
                g.fillRect(right, top, box.x() + box.wide() - right, bottom - top);
            }
            g.setStroke(ROUND);
            g.setLineWidth(2);
            g.strokeRect(box.x(), box.y(), box.wide(), box.high());
        }
        if (holding != null && holding.meets(pane.area())) {
            Box box = seen(sight.box(pane, holding));
            g.setStroke(ROUND);
            g.setLineWidth(1.5);
            g.setLineCap(StrokeLineCap.BUTT);
            g.setLineDashes(5, 3);
            g.strokeRect(box.x(), box.y(), box.wide(), box.high());
            g.setLineDashes();
        }
    }

    /** Only as much as can be seen, as a whole column is very long. */
    private Box seen(Box box) {
        double x = Math.max(box.x(), -10);
        double y = Math.max(box.y(), -10);
        return new Box(x, y, Math.min(box.x() + box.wide(), getWidth() + 10) - x, Math.min(box.y() + box.high(), getHeight() + 10) - y);
    }

    private void headings(GraphicsContext g, Sight sight, BookEditor editor, double wide, double high) {
        Color fore = Color.grayRgb(FxIcons.isDark() ? 0xE6 : 0x24);
        Color back = Color.grayRgb(FxIcons.isDark() ? 0x2B : 0xF1);
        g.setFont(Font.font(9 * sight.scale()));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(back);
        g.fillRect(0, 0, wide, sight.headHigh());
        g.fillRect(0, 0, sight.headWide(), high);
        for (Pane pane : sight.panes()) {
            Box box = pane.box();
            if (box.y() <= sight.headHigh() + 0.01) {
                g.save();
                clip(g, new Box(box.x(), 0, box.wide(), sight.headHigh()));
                for (int column = pane.area().left(); column <= pane.area().right(); column++) {
                    Box cell = sight.box(pane, Area.of(pane.area().top(), column));
                    heading(g, new Box(cell.x(), 0, cell.wide(), sight.headHigh()), Area.column(column), column >= editor.area().left() && column <= editor.area().right(), fore);
                }
                g.restore();
            }
            if (box.x() <= sight.headWide() + 0.01) {
                g.save();
                clip(g, new Box(0, box.y(), sight.headWide(), box.high()));
                for (int row = pane.area().top(); row <= pane.area().bottom(); row++) {
                    Box cell = sight.box(pane, Area.of(row, pane.area().left()));
                    heading(g, new Box(0, cell.y(), sight.headWide(), cell.high()), String.valueOf(row + 1), row >= editor.area().top() && row <= editor.area().bottom(), fore);
                }
                g.restore();
            }
        }
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.BASELINE);
        g.setFill(EDGE);
        Box last = sight.panes().getLast().box();   // the part that scrolls
        if (editor.shown().frozenRows() > 0) {
            g.fillRect(0, last.y() - 1, wide, 1.5);
        }
        if (editor.shown().frozenColumns() > 0) {
            g.fillRect(last.x() - 1, 0, 1.5, high);
        }
    }

    private static void heading(GraphicsContext g, Box box, String words, boolean selected, Color fore) {
        if (selected) {
            g.setFill(Color.color(ROUND.getRed(), ROUND.getGreen(), ROUND.getBlue(), 0.27));
            g.fillRect(box.x(), box.y(), box.wide(), box.high());
        }
        g.setFill(Color.color(fore.getRed(), fore.getGreen(), fore.getBlue(), 0.24));
        g.fillRect(box.x() + box.wide() - 1, box.y(), 1, box.high());
        g.fillRect(box.x(), box.y() + box.high() - 1, box.wide(), 1);
        if (box.wide() > 6 && box.high() > 6) {
            g.setFill(fore);
            g.fillText(words, box.x() + box.wide() / 2, box.y() + box.high() / 2);
        }
    }
}
