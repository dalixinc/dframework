package com.dframework.kb.fx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.Article;
import com.dframework.kb.Block;
import com.dframework.kb.Inline;
import com.dframework.kb.KnowledgeBaseInfo;

/**
 * An article: a line about it, its contents on the left, and the article on the right. Picking a heading in the
 * contents, or a link in the article, goes to that heading; each code block has a Copy button. With no article, the line
 * is all there is. The article is laid out as JavaFX text, so nothing in it is read as HTML. The Knowledge Base's
 * entries use it, and so can an application's own help.
 */
public class ArticleView extends BorderPane {

    /** The colours an article is shown in, for light and dark themes. */
    private record Palette(Color text, Color muted, Color link, String codeBackground, String border) {
        static Palette of(boolean dark) {
            return dark
                    ? new Palette(Color.web("#E6EDF3"), Color.web("#9198A1"), Color.web("#4493F8"),
                            "rgba(255,255,255,0.07)", "#3D444D")
                    : new Palette(Color.web("#1F2328"), Color.web("#59636E"), Color.web("#0969DA"),
                            "rgba(0,0,0,0.05)", "#D1D9E0");
        }
    }

    private final Article article;
    private final Consumer<String> elsewhere;
    private final ListView<Block.Heading> contents = new ListView<>();
    private final VBox body = new VBox(6);
    private final ScrollPane scroll = new ScrollPane(body);
    private final Map<String, Node> anchors = new HashMap<>();
    private final Label source = new Label();
    private final Consumer<FxTheme> themeListener = theme -> Platform.runLater(this::build);
    private Palette palette = Palette.of(false);
    private double fontSize = 13;
    private String fontFamily = "System";

    /**
     * @param article what to show, or null if there's only a note
     * @param note a line to go above it, or an empty one for none
     * @param elsewhere follows a link that isn't to a heading in this article, given as it's written. With null, such
     *     links are shown but not followed
     */
    public ArticleView(Article article, String note, Consumer<String> elsewhere) {
        this.article = article;
        this.elsewhere = elsewhere;
        setPadding(new Insets(8));

        source.setText(note);
        source.setWrapText(true);
        if (article != null) {
            // With no article, the note is the screen's message, so it isn't greyed.
            source.getStyleClass().add("text-muted");
        }
        BorderPane.setMargin(source, new Insets(0, 0, 6, 0));
        if (!note.isEmpty()) {
            setTop(source);
        }

        if (article != null) {
            contents.getItems().setAll(article.contents());
            contents.setAccessibleText("Contents");
            contents.setCellFactory(list -> new HeadingCell());
            contents.getStyleClass().add("dense");
            contents.setFixedCellSize(26);
            contents.getSelectionModel().selectedItemProperty().addListener((o, was, heading) -> {
                if (heading != null) {
                    goTo(heading.anchor());
                }
            });
            VBox left = new VBox(4, new Label("Contents"), contents);
            VBox.setVgrow(contents, Priority.ALWAYS);

            body.setPadding(new Insets(4, 12, 12, 10));
            body.setFillWidth(true);
            scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.setAccessibleText(article.title());

            SplitPane split = new SplitPane(left, scroll);
            split.setDividerPositions(0.27);
            SplitPane.setResizableWithParent(left, false);
            setCenter(split);
        }

        // Rebuilt when the theme changes, listening only while on screen so a closed view can go.
        sceneProperty().addListener((o, was, scene) -> {
            if (scene == null) {
                FxThemeManager.removeThemeListener(themeListener);
            } else if (was == null) {
                FxThemeManager.addThemeListener(themeListener);
            }
        });
        build();
    }

    /** Lays the article out in the current theme's colours. */
    private void build() {
        Font base = Font.getDefault();
        fontSize = base.getSize();
        fontFamily = base.getFamily();
        if (article == null) {
            return;
        }
        palette = Palette.of(FxThemeManager.current().map(FxTheme::isDark).orElse(false));
        double at = scroll.getVvalue();
        anchors.clear();
        List<Node> nodes = new ArrayList<>();
        for (Block block : article.blocks()) {
            nodes.add(block(block));
        }
        body.getChildren().setAll(nodes);
        scroll.setVvalue(at);
    }

    private Node block(Block block) {
        return switch (block) {
            case Block.Heading h -> {
                double size = switch (h.level()) {
                    case 1 -> fontSize * 1.7;
                    case 2 -> fontSize * 1.4;
                    case 3 -> fontSize * 1.15;
                    default -> fontSize;
                };
                TextFlow flow = flow(h.text(), size, true);
                VBox.setMargin(flow, new Insets(h.level() <= 2 ? 12 : 8, 0, 0, 0));
                anchors.putIfAbsent(h.anchor(), flow);
                yield flow;
            }
            case Block.Paragraph p -> flow(p.text(), fontSize, false);
            case Block.ListBlock l -> list(l);
            case Block.CodeBlock c -> code(c);
            case Block.Table t -> table(t);
            case Block.Rule r -> new Separator();
        };
    }

    private Node list(Block.ListBlock list) {
        VBox items = new VBox(3);
        int number = list.start();
        for (Block.ListItem item : list.items()) {
            Text marker = new Text(list.ordered() ? number++ + "." : "•");
            marker.setFill(palette.text());
            marker.setFont(Font.font(fontFamily, fontSize));
            StackPane markerBox = new StackPane(marker);
            markerBox.setAlignment(Pos.TOP_RIGHT);
            markerBox.setMinWidth(list.ordered() ? 26 : 16);
            markerBox.setPadding(new Insets(0, 6, 0, 0));
            VBox inner = new VBox(3, flow(item.text(), fontSize, false));
            for (Block.ListBlock child : item.children()) {
                inner.getChildren().add(list(child));
            }
            HBox.setHgrow(inner, Priority.ALWAYS);
            items.getChildren().add(new HBox(markerBox, inner));
        }
        return items;
    }

    private Node code(Block.CodeBlock code) {
        Text text = new Text(code.code());
        text.setFill(palette.text());
        text.setFont(Font.font("monospace", fontSize - 1));
        TextFlow flow = new TextFlow(text);
        flow.setPadding(new Insets(0, 64, 0, 0));   // room for the Copy button
        Button copy = new Button("Copy");
        copy.setTooltip(new Tooltip("Copy this code"));
        copy.setFocusTraversable(true);
        copy.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(code.code());
            Clipboard.getSystemClipboard().setContent(content);
        });
        StackPane.setAlignment(copy, Pos.TOP_RIGHT);
        StackPane box = new StackPane(flow, copy);
        box.setStyle("-fx-background-color: " + palette.codeBackground() + "; -fx-background-radius: 4;");
        box.setPadding(new Insets(8, 10, 8, 10));
        if (!code.isDiagram()) {
            return box;
        }
        Text note = new Text(KnowledgeBaseInfo.DIAGRAM_NOTE);
        note.setFill(palette.muted());
        note.setFont(Font.font(fontFamily, FontWeight.NORMAL, FontPosture.ITALIC, fontSize));
        return new VBox(4, new TextFlow(note), box);
    }

    private Node table(Block.Table table) {
        GridPane grid = new GridPane();
        int columns = table.header().size();
        // Each column as wide as its longest text suggests, shrinking to fit the width it's given, but never
        // narrower than its longest word, so a short column such as a year isn't broken mid-word.
        double charWidth = textWidth("x", false);
        double[] widest = new double[columns];
        double[] longestWord = new double[columns];
        for (int c = 0; c < columns; c++) {
            measure(Inline.plain(table.header().get(c)), true, charWidth, c, widest, longestWord);
            for (List<List<Inline>> row : table.rows()) {
                measure(Inline.plain(row.get(c)), false, charWidth, c, widest, longestWord);
            }
        }
        for (int c = 0; c < columns; c++) {
            ColumnConstraints column = new ColumnConstraints();
            // 12 for the cell's padding, and a little more so a word never meets the border; but a very long
            // word, such as a cipher suite's name, may wrap rather than push the table off the page.
            double least = Math.min(longestWord[c] + 16, 180);
            column.setMinWidth(least);
            column.setPrefWidth(Math.max(least, widest[c]));
            column.setHgrow(Priority.ALWAYS);
            column.setFillWidth(true);
            grid.getColumnConstraints().add(column);
        }
        grid.setMinWidth(0);
        for (int c = 0; c < columns; c++) {
            grid.add(cell(table.header().get(c), true), c, 0);
        }
        for (int r = 0; r < table.rows().size(); r++) {
            for (int c = 0; c < columns; c++) {
                grid.add(cell(table.rows().get(r).get(c), false), c, r + 1);
            }
        }
        grid.setStyle("-fx-border-color: " + palette.border() + "; -fx-border-width: 1 0 0 1;");
        VBox.setMargin(grid, new Insets(2, 0, 6, 0));
        return grid;
    }

    /** Notes one cell's text: its length up to a limit, as a width, and its longest word's width. */
    private void measure(String text, boolean bold, double charWidth, int column, double[] widest,
            double[] longestWord) {
        for (String word : text.split("\\s+")) {
            longestWord[column] = Math.max(longestWord[column], textWidth(word, bold));
        }
        widest[column] = Math.max(widest[column], Math.min(40, Math.max(6, text.length())) * charWidth);
    }

    private double textWidth(String text, boolean bold) {
        Text measure = new Text(text);
        measure.setFont(Font.font(fontFamily, bold ? FontWeight.BOLD : FontWeight.NORMAL, fontSize - 1));
        return measure.getLayoutBounds().getWidth();
    }

    private Node cell(List<Inline> text, boolean header) {
        StackPane cell = new StackPane(flow(text, fontSize - 1, header));
        cell.setAlignment(Pos.TOP_LEFT);
        cell.setPadding(new Insets(3, 6, 3, 6));
        cell.setMaxHeight(Double.MAX_VALUE);
        cell.setStyle("-fx-border-color: " + palette.border() + "; -fx-border-width: 0 1 1 0;"
                + (header ? " -fx-background-color: " + palette.codeBackground() + ";" : ""));
        return cell;
    }

    private TextFlow flow(List<Inline> inlines, double size, boolean bold) {
        TextFlow flow = new TextFlow();
        flow.getChildren().addAll(pieces(inlines, size, bold, false));
        return flow;
    }

    private List<Node> pieces(List<Inline> inlines, double size, boolean bold, boolean italic) {
        List<Node> pieces = new ArrayList<>();
        for (Inline inline : inlines) {
            switch (inline) {
                case Inline.Text t -> pieces.add(text(t.text(), size, bold, italic, palette.text()));
                case Inline.Strong s -> pieces.addAll(pieces(s.children(), size, true, italic));
                case Inline.Emphasis e -> pieces.addAll(pieces(e.children(), size, bold, true));
                case Inline.Code c -> {
                    Text code = new Text(c.code());
                    code.setFill(palette.text());
                    code.setFont(Font.font("monospace", bold ? FontWeight.BOLD : FontWeight.NORMAL, size - 1));
                    pieces.add(code);
                }
                case Inline.Link l -> {
                    if (l.isInternal() || elsewhere != null) {
                        for (Node piece : pieces(l.children(), size, bold, italic)) {
                            if (piece instanceof Text t) {
                                t.setFill(palette.link());
                                t.setUnderline(true);
                                t.setCursor(Cursor.HAND);
                                t.setOnMouseClicked(e -> follow(l));
                            }
                            pieces.add(piece);
                        }
                    } else {
                        // An address is shown, not followed: the article opens with no internet.
                        pieces.addAll(pieces(l.children(), size, bold, italic));
                        pieces.add(text(" (" + l.target() + ")", size, bold, italic, palette.text()));
                    }
                }
                case Inline.Break b -> pieces.add(new Text("\n"));
            }
        }
        return pieces;
    }

    private void follow(Inline.Link link) {
        if (link.isInternal()) {
            goTo(link.anchor());
        } else {
            elsewhere.accept(link.target());
        }
    }

    private Text text(String s, double size, boolean bold, boolean italic, Color fill) {
        Text t = new Text(s);
        t.setFill(fill);
        t.setFont(Font.font(fontFamily, bold ? FontWeight.BOLD : FontWeight.NORMAL,
                italic ? FontPosture.ITALIC : FontPosture.REGULAR, size));
        return t;
    }

    /** Scrolls the article so the heading with this anchor is at the top. */
    public final void goTo(String anchor) {
        Node node = anchors.get(anchor);
        if (node == null) {
            return;
        }
        scroll.layout();
        double contentHeight = body.getBoundsInLocal().getHeight();
        double viewport = scroll.getViewportBounds().getHeight();
        if (contentHeight <= viewport) {
            return;
        }
        double y = Math.max(0, node.getBoundsInParent().getMinY() - 4);
        scroll.setVvalue(Math.min(1, y / (contentHeight - viewport)));
    }

    /** Back to the start of the article. */
    public final void toTop() {
        if (article != null) {
            contents.getSelectionModel().clearSelection();
            scroll.setVvalue(0);
        }
    }

    /** Puts the keyboard in the contents list, when there's an article. */
    public final void focusContents() {
        if (article != null) {
            contents.requestFocus();
        }
    }

    /** What it shows, if it isn't only a note. */
    public final Optional<Article> article() {
        return Optional.ofNullable(article);
    }

    // ---- for tests ---------------------------------------------------------------------------

    ListView<Block.Heading> contentsList() {
        return contents;
    }

    /** The article itself, for tests. */
    public final VBox body() {
        return body;
    }

    /** How far down it's scrolled, from 0 to 1, for tests. */
    public final double scrollPosition() {
        return scroll.getVvalue();
    }

    String sourceText() {
        return source.getText();
    }

    /** Sections indented under their chapters. */
    private static final class HeadingCell extends ListCell<Block.Heading> {
        @Override
        protected void updateItem(Block.Heading heading, boolean empty) {
            super.updateItem(heading, empty);
            if (empty || heading == null) {
                setText(null);
                setStyle("");
                setTooltip(null);
            } else {
                setText(heading.plainText());
                setTooltip(new Tooltip(heading.plainText()));
                setStyle("-fx-padding: 0 4 0 " + (6 + (heading.level() - 2) * 14) + ";"
                        + (heading.level() == 2 ? " -fx-font-weight: bold;" : ""));
            }
        }
    }
}
