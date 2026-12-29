package com.dframework.dscribbler.fx;

import com.dframework.dscribbler.Entry;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Hit;
import com.dframework.dscribbler.NotesDesk;
import com.dframework.dscribbler.Page;
import com.dframework.dscribbler.Pictures;
import com.dframework.fx.FxIcons;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.fx.FxHelpWindow;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.fxmisc.flowless.VirtualizedScrollPane;

/**
 * DScribbler's one screen: the notebooks and the chosen one's sections, then the chosen section's pages, then the page.
 * While there's something in Search, the pages it finds take the place of the section's pages.
 */
final class FxNotesView extends BorderPane {

    /** Something that may fail to write a file. */
    private interface Work {
        void run() throws IOException;
    }

    /** Takes a name. */
    private interface Naming {
        void run(String name) throws IOException;
    }

    private final NotesDesk desk;
    final TextField search = new TextField();
    final ListView<Entry> notebooks = list("Notebooks");
    final ListView<Entry> sections = list("Sections");
    final ListView<Entry> pages = list("Pages");
    final ListView<Hit> results = new ListView<>();
    final TextField title = new TextField();
    final PageArea body;
    final Label status = new Label(" ");
    private final Label found = new Label(" ");
    private final Node pagesColumn;
    private final Node resultsColumn;
    private final Button addSection;
    private final Button addPage;
    private final PauseTransition saveSoon = new PauseTransition(Duration.millis(NotesDesk.SAVE_AFTER_MILLIS));
    private Page drawn;
    private boolean drawing;

    /** Asks for a name: what's asked, and the name to start with. Null if cancelled. A seam for tests. */
    BiFunction<String, String, String> askName = this::askForName;

    /** Asks before a delete. A seam for tests. */
    Predicate<String> confirm = question -> ask(question, "Delete");

    /** Asks before a picture is taken off the page. A seam for tests. */
    Predicate<String> confirmRemove = question -> ask(question, "Remove");

    FxNotesView(NotesDesk desk) {
        this.desk = desk;
        body = new PageArea(desk);
        body.confirm = count -> confirmRemove.test(Pictures.removeQuestion(count));
        body.problem = message -> say("Couldn't paste: " + message, true);
        setPadding(new Insets(8, 10, 8, 10));

        search.setPromptText("Search the titles and text of every page");
        search.setAccessibleText("Search");
        Label searchLabel = new Label("Search");
        searchLabel.setMinWidth(Region.USE_PREF_SIZE);
        withIcon(() -> searchLabel.setGraphic(FxIcons.view(FxIcons.small("search", 16), 16)));
        HBox top = new HBox(8, searchLabel, search, FxHelpWindow.button(Help.DECK));
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(0, 0, 8, 0));
        HBox.setHgrow(search, Priority.ALWAYS);
        setTop(top);

        addSection = button("add", "+", "New section", this::addSection);
        addPage = button("add", "+", "New page", this::addPage);
        VBox left = new VBox(8, column("Notebooks", notebooks, button("add", "+", "New notebook", this::addNotebook)),
                column("Sections", sections, addSection));
        left.getChildren().forEach(child -> VBox.setVgrow(child, Priority.ALWAYS));

        found.setStyle("-fx-font-weight: bold;");
        found.setPadding(new Insets(6, 0, 6, 0));
        results.setCellFactory(view -> new HitCell());
        results.setAccessibleText("Search results");
        VBox.setVgrow(results, Priority.ALWAYS);
        pagesColumn = column("Pages", pages, addPage);
        resultsColumn = new VBox(4, found, results);
        resultsColumn.setVisible(false);
        StackPane middle = new StackPane(pagesColumn, resultsColumn);

        title.setPromptText("Title");
        title.setAccessibleText("Title");
        title.setStyle("-fx-font-weight: bold; -fx-font-size: 1.4em;");
        body.setAccessibleText("Text");
        StackPane paper = new StackPane(new VirtualizedScrollPane<>(body));
        paper.setPadding(new Insets(1));   // room for its border
        paper.getStyleClass().add("dscribbler-paper");
        withIcon(() -> {   // which also runs when the theme changes
            paper.getStyleClass().remove("dscribbler-plain");
            if (!FxThemeManager.current().map(FxTheme::isAtlantaFx).orElse(false)) {
                paper.getStyleClass().add("dscribbler-plain");
            }
        });
        paper.getStylesheets().add(PageArea.class.getResource("page.css").toExternalForm());
        VBox page = new VBox(6, title, paper, status);
        VBox.setVgrow(paper, Priority.ALWAYS);

        left.setPadding(new Insets(0, 6, 0, 0));
        middle.setPadding(new Insets(0, 6, 0, 6));
        page.setPadding(new Insets(0, 0, 0, 6));
        left.setMinWidth(130);
        middle.setMinWidth(130);
        page.setMinWidth(220);
        SplitPane split = new SplitPane(left, middle, page);
        split.setStyle("-fx-background-color: transparent; -fx-padding: 0;");
        split.setDividerPositions(0.22, 0.47);
        SplitPane.setResizableWithParent(left, false);
        SplitPane.setResizableWithParent(middle, false);
        setCenter(split);

        wireUp();
        draw();
    }

    private static ListView<Entry> list(String name) {
        ListView<Entry> list = new ListView<>();
        list.setAccessibleText(name);
        list.setMinHeight(60);
        list.setPrefSize(150, 150);
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Entry entry, boolean empty) {
                super.updateItem(entry, empty);
                setText(empty || entry == null ? null : entry.label());
                setPrefWidth(0);   // a long name ends in "…" and doesn't make the list scroll sideways
            }
        });
        return list;
    }

    /** Sets an icon now, and again when the theme or the icon set changes. */
    private static void withIcon(Runnable set) {
        set.run();
        FxIcons.onChange(set);
    }

    /** @param text what it says when the icon set, Classic, has no such icon */
    private static Button button(String icon, String text, String tip, Runnable action) {
        Button button = new Button();
        button.setTooltip(new Tooltip(tip));
        button.setAccessibleText(tip);
        button.setStyle("-fx-padding: 4; -fx-background-color: transparent; -fx-border-color: transparent;");
        button.setMinWidth(Region.USE_PREF_SIZE);
        withIcon(() -> {
            button.setGraphic(FxIcons.view(FxIcons.small(icon, 16), 16));
            button.setText(button.getGraphic() == null ? text : null);
        });
        button.setOnAction(e -> action.run());
        return button;
    }

    /** A list under its heading, with New, Rename and Delete beside the heading, and F2 and Delete in the list. */
    private Node column(String heading, ListView<Entry> list, Button add) {
        String one = heading.substring(0, heading.length() - 1).toLowerCase(Locale.ROOT);
        Runnable renaming = () -> rename(list.getSelectionModel().getSelectedItem());
        Runnable deleting = () -> delete(list.getSelectionModel().getSelectedItem());
        Button rename = button("edit", "Aa", "Rename this " + one + " (F2)", renaming);
        Button delete = button("delete", "\u00d7", "Delete this " + one + " (Delete)", deleting);
        rename.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        delete.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        list.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.F2) {
                renaming.run();
                e.consume();
            } else if (e.getCode() == KeyCode.DELETE) {
                deleting.run();
                e.consume();
            }
        });
        Label label = new Label(heading);
        label.setStyle("-fx-font-weight: bold;");
        label.setLabelFor(list);
        label.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(label, Priority.ALWAYS);
        HBox head = new HBox(label, add, rename, delete);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox column = new VBox(4, head, list);
        VBox.setVgrow(list, Priority.ALWAYS);
        return column;
    }

    private void wireUp() {
        for (ListView<Entry> list : List.of(notebooks, sections, pages)) {
            list.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
                if (!drawing && now != null) {
                    later(() -> desk.choose(now));
                }
            });
        }
        results.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (!drawing && now != null) {
                later(() -> desk.choose(now.page()));
            }
        });
        search.textProperty().addListener(o -> showResults());
        search.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                search.clear();
                e.consume();
            }
        });
        title.textProperty().addListener((o, was, now) -> typed());
        body.plainTextChanges().subscribe(change -> typed());   // a picture counts as a character
        title.setOnAction(e -> body.requestFocus());
        saveSoon.setOnFinished(e -> save());
    }

    // ---- behaviour ------------------------------------------------------------------------

    private void typed() {
        if (!drawing) {
            desk.type(title.getText(), body.text());
            say("Saving\u2026", false);
            saveSoon.playFromStart();
        }
    }

    /** Saves what's typed now. */
    void save() {
        saveSoon.stop();
        try {
            desk.save();
            say(desk.page() == null ? " " : "Saved", false);
            pages.refresh();   // its title may have changed
            results.refresh();
        } catch (IOException e) {
            say("Couldn't save this page: " + e.getMessage(), true);
        }
    }

    /** A list can't be refilled while it's telling of a new selection, so this waits until it has. */
    private void later(Work work) {
        javafx.application.Platform.runLater(() -> attempt(work));
    }

    /** Does it, then draws what's now on the desk. A failure is said, and leaves the page as it is. */
    private void attempt(Work work) {
        String problem = null;
        try {
            work.run();
        } catch (IOException e) {
            problem = e.getMessage();
        }
        draw();
        if (problem != null) {
            say("That didn't work: " + problem, true);
        }
    }

    private void say(String text, boolean bad) {
        status.setText(text);
        status.setStyle(bad ? "-fx-text-fill: #E0443E;" : "-fx-opacity: 0.7;");
    }

    private void draw() {
        drawing = true;
        try {
            fill(notebooks, desk.notebooks(), desk.notebook());
            fill(sections, desk.sections(), desk.section());
            fill(pages, desk.pages(), desk.page());
            boolean any = desk.page() != null;
            boolean other = drawn != desk.page();
            if (other || !title.getText().equals(desk.title())) {
                title.setText(desk.title());
            }
            if (other || !body.text().equals(desk.body())) {
                body.text(desk.body());   // which also forgets what could be undone
                body.moveTo(0);
                body.requestFollowCaret();
            }
            drawn = desk.page();
            title.setDisable(!any);
            body.setDisable(!any);
            addSection.setDisable(desk.notebook() == null);
            addPage.setDisable(desk.section() == null);
            say(any ? desk.unsaved() ? "Saving\u2026" : "Saved" : nothing(), false);
        } finally {
            drawing = false;
        }
    }

    private String nothing() {
        return desk.notebook() == null ? "No notebooks. Add one with + beside Notebooks."
                : desk.section() == null ? "No sections. Add one with + beside Sections."
                : "No pages. Add one with + beside Pages.";
    }

    private static void fill(ListView<Entry> list, List<? extends Entry> entries, Entry chosen) {
        if (!list.getItems().equals(entries)) {
            list.getItems().setAll(entries);
        }
        if (chosen == null) {
            list.getSelectionModel().clearSelection();
        } else if (list.getSelectionModel().getSelectedItem() != chosen) {
            list.getSelectionModel().select(chosen);
            list.scrollTo(chosen);
        }
        list.refresh();
    }

    private void showResults() {
        String query = search.getText();
        boolean searching = !query.isBlank();
        pagesColumn.setVisible(!searching);
        resultsColumn.setVisible(searching);
        if (searching) {
            attempt(() -> {
                List<Hit> hits = desk.search(query);
                drawing = true;
                results.getSelectionModel().clearSelection();
                results.getItems().setAll(hits);
                drawing = false;
                found.setText(NotesDesk.found(hits));
            });
        }
    }

    void addNotebook() {
        named("Name of the new notebook:", "", desk::addNotebook);
    }

    void addSection() {
        if (desk.notebook() != null) {
            named("Name of the new section:", "", desk::addSection);
        }
    }

    void addPage() {
        search.clear();
        attempt(desk::addPage);
        title.requestFocus();
    }

    void rename(Entry entry) {
        if (entry != null) {
            named("New name for this " + entry.kind() + ":", entry.name(), name -> desk.rename(entry, name));
        }
    }

    void delete(Entry entry) {
        if (entry != null && confirm.test(NotesDesk.deleteQuestion(entry))) {
            attempt(() -> desk.delete(entry));
        }
    }

    private void named(String question, String start, Naming work) {
        String name = askName.apply(question, start);
        if (name != null && !name.isBlank()) {
            attempt(() -> work.run(name));
        }
    }

    private String askForName(String question, String start) {
        TextInputDialog dialog = new TextInputDialog(start);
        dialog.setTitle("DScribbler");
        dialog.setHeaderText(null);
        dialog.setGraphic(null);
        dialog.setContentText(question);
        dialog.initOwner(getScene().getWindow());
        return dialog.showAndWait().orElse(null);
    }

    private boolean ask(String question, String yes) {
        ButtonType delete = new ButtonType(yes, ButtonData.OTHER);
        ButtonType cancel = new ButtonType("Cancel", ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.WARNING, question, delete, cancel);
        alert.setTitle(yes);
        alert.setHeaderText(null);
        alert.initOwner(getScene().getWindow());
        ((Button) alert.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == delete;
    }

    void focusSearch() {
        search.requestFocus();
        search.selectAll();
    }

    void focusPage() {
        if (body.getScene() != null) {
            body.requestFocus();
            return;
        }
        // The split pane puts the page in the window only when it's first drawn, so wait for that.
        body.sceneProperty().addListener(new javafx.beans.value.ChangeListener<>() {
            @Override
            public void changed(javafx.beans.value.ObservableValue<? extends javafx.scene.Scene> scene,
                    javafx.scene.Scene was, javafx.scene.Scene now) {
                scene.removeListener(this);
                javafx.application.Platform.runLater(body::requestFocus);
            }
        });
    }

    /** Saves what's typed, as the window closes. */
    void dispose() {
        saveSoon.stop();
        try {
            desk.close();
        } catch (IOException e) {
            System.err.println("DScribbler couldn't save the page: " + e.getMessage());
        }
    }

    /** A page found: its title, where it is, and the words around the match. */
    private static final class HitCell extends ListCell<Hit> {

        private final Label name = new Label();
        private final Label where = new Label();
        private final Label extract = new Label();
        private final VBox box = new VBox(2, name, where, extract);

        HitCell() {
            name.setStyle("-fx-font-weight: bold;");
            where.setStyle("-fx-font-style: italic;");
            extract.setWrapText(true);
            extract.setMinHeight(Region.USE_PREF_SIZE);
            extract.prefWidthProperty().bind(widthProperty().subtract(24));   // so it wraps to the column
            setPrefWidth(0);
        }

        @Override
        protected void updateItem(Hit hit, boolean empty) {
            super.updateItem(hit, empty);
            if (empty || hit == null) {
                setGraphic(null);
                return;
            }
            name.setText(hit.page().label());
            where.setText(hit.where());
            extract.setText(hit.extract());
            setGraphic(box);
        }
    }
}
