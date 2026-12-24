package com.dframework.substack.fx;

import java.net.URI;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.fx.FxIcons;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.substack.Feed;
import com.dframework.substack.FeedProblem;
import com.dframework.substack.FeedSource;
import com.dframework.substack.Post;
import com.dframework.substack.Publications;
import com.dframework.substack.SubstackReaderInfo;

/**
 * Substack RSS reader's JavaFX screen: the address to add, the publications (each shown or hidden), the subject
 * filter, the posts newest first, and the chosen post as readable text. Feeds are read off the JavaFX thread.
 */
final class SubstackReaderView extends BorderPane {

    static final String GOOD = "#27AE60";
    static final String BAD = "#E0443E";
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK);

    private final FxPluginContext context;
    private final FeedSource source;
    private final Publications publications;

    private final TextField address = new TextField();
    private final Button add = new Button("Add");
    private final Button refresh = new Button("Refresh");
    private final Label message = sentence();
    private final TableView<Publications.Publication> publicationTable = new TableView<>();
    private final Button remove = new Button("Remove");
    private final TextField subject = new TextField();
    private final Button clearSubject = new Button("Clear");
    private final TableView<Post> postTable = new TableView<>();
    private final TextArea postText = new TextArea();
    private final Label postNote = sentence();
    private final Label postsEmpty = new Label("Add a publication to see its posts here.");
    private Task<?> task;
    private boolean busy;

    SubstackReaderView(FxPluginContext context, FeedSource source) {
        this.context = context;
        this.source = source;
        this.publications = Publications.load(context.preferences());
        setPadding(new Insets(8));

        address.setPromptText("daleman1.substack.com");
        address.setAccessibleText("Publication's address");
        address.setTooltip(new Tooltip("A publication's address, such as daleman1.substack.com, its full address, "
                + "or its feed's address. No sign-in: only its public feed is read."));
        add.setTooltip(new Tooltip("Add this publication, if its address answers with a feed"));
        refresh.setTooltip(new Tooltip("Read every publication's feed again"));
        remove.setTooltip(new Tooltip("Take the chosen publication, and its posts, out of the list"));
        subject.setAccessibleText("Subject");
        subject.setPromptText("A word, or part of one");
        subject.setTooltip(new Tooltip("Show only the posts with this word, or part of a word, in their title or "
                + "text. Capitals don't matter."));
        clearSubject.setTooltip(new Tooltip("Clear the subject and show every post again"));
        clearSubject.setAccessibleText("Clear subject");
        for (Button b : List.of(add, refresh, remove, clearSubject)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        postText.setEditable(false);
        postText.setWrapText(true);
        postText.setAccessibleText("Post");

        TableColumn<Publications.Publication, Boolean> show = new TableColumn<>("Show");
        show.setCellValueFactory(c -> new javafx.beans.property.ReadOnlyObjectWrapper<>(!c.getValue().hidden()));
        show.setCellFactory(c -> new ShowCell());
        show.setPrefWidth(55);
        show.setSortable(false);
        TableColumn<Publications.Publication, String> name = new TableColumn<>("Publication");
        name.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().name()
                + publications.problem(c.getValue().feed()).map(x -> " (couldn't be read)").orElse("")));
        name.setPrefWidth(150);
        show.setMinWidth(58);
        show.setMaxWidth(70);
        TableColumn<Publications.Publication, String> count = new TableColumn<>("Posts");
        count.setCellValueFactory(c -> new ReadOnlyStringWrapper(publications.postCount(c.getValue().feed())
                .map(String::valueOf).orElse("\u2013")));
        count.setPrefWidth(55);
        count.setMinWidth(58);
        count.setMaxWidth(70);
        publicationTable.getColumns().add(show);
        publicationTable.getColumns().add(name);
        publicationTable.getColumns().add(count);
        publicationTable.setPlaceholder(wrapped("No publications yet. Type one's address above and press Add."));
        publicationTable.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

        TableColumn<Post, String> date = new TableColumn<>("Date");
        date.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().published()
                .map(t -> DATE.format(t.atZone(ZoneId.systemDefault()))).orElse("")));
        date.setPrefWidth(95);
        date.setMinWidth(105);
        date.setMaxWidth(120);
        TableColumn<Post, String> from = new TableColumn<>("Publication");
        from.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().publication()));
        from.setPrefWidth(130);
        from.setMinWidth(90);
        TableColumn<Post, String> title = new TableColumn<>("Title");
        title.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()
                + (c.getValue().partial() ? "  (part)" : "")));
        title.setPrefWidth(340);
        for (TableColumn<Post, String> c : List.of(date, from, title)) {
            c.setSortable(false);
            postTable.getColumns().add(c);
        }
        postsEmpty.setWrapText(true);
        postTable.setPlaceholder(postsEmpty);
        postTable.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        // Columns that fit the width, and compact rows, so the lists show enough in a small window.
        for (TableView<?> t : List.of(publicationTable, postTable)) {
            t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            t.setFixedCellSize(28);
        }

        HBox.setHgrow(address, Priority.ALWAYS);
        HBox addRow = row(new Label("Publication"), address, add, refresh);
        VBox top = new VBox(4, addRow, message);
        setTop(top);

        HBox removeRow = row(remove);
        VBox left = new VBox(4, new Label("Publications"), publicationTable, removeRow);
        VBox.setVgrow(publicationTable, Priority.ALWAYS);
        HBox.setHgrow(subject, Priority.ALWAYS);
        HBox subjectRow = row(new Label("Subject"), subject, clearSubject);
        VBox posts = new VBox(4, subjectRow, postTable);
        VBox.setVgrow(postTable, Priority.ALWAYS);
        VBox reader = new VBox(4, postText, postNote);
        VBox.setVgrow(postText, Priority.ALWAYS);
        SplitPane right = new SplitPane(posts, reader);
        right.setOrientation(Orientation.VERTICAL);
        right.setDividerPositions(0.5);
        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.32);
        BorderPane.setMargin(split, new Insets(6, 0, 0, 0));
        setCenter(split);

        add.setOnAction(e -> addPublication());
        address.setOnAction(e -> addPublication());
        refresh.setOnAction(e -> refresh());
        remove.setOnAction(e -> removeChosen());
        clearSubject.setOnAction(e -> clearSubject());
        subject.textProperty().addListener(o -> {
            publications.setSubject(subject.getText());
            showPosts();
        });
        publicationTable.getSelectionModel().selectedItemProperty().addListener(o -> showButtons());
        postTable.getSelectionModel().selectedItemProperty().addListener(o -> showChosenPost());

        applyIcons();
        FxIcons.onChange(this::applyIcons);
        showPublications();
        showPosts();
        busy(false);
        if (!publications.list().isEmpty()) {
            refresh();
        }
    }

    private void applyIcons() {
        add.setGraphic(icon("add"));
        refresh.setGraphic(icon("refresh"));
        remove.setGraphic(icon("remove"));
        clearSubject.setGraphic(icon("clear"));
    }

    private static Node icon(String id) {
        return FxIcons.view(FxIcons.small(id, 16), 16);
    }

    private static HBox row(Node... nodes) {
        HBox h = new HBox(6, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Label wrapped(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        return l;
    }

    static Label sentence() {
        Label l = new Label();
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setMinHeight(Region.USE_PREF_SIZE);
        l.setVisible(false);
        l.setManaged(false);
        return l;
    }

    private static void say(Label l, String colour, String text) {
        l.setStyle(colour == null ? "" : "-fx-text-fill: " + colour + ";");
        l.setText(text);
        l.setVisible(!text.isBlank());
        l.setManaged(!text.isBlank());
    }

    private void toast(BiFunction<Node, String, DToast> kind, String text) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, text);
        }
    }

    private static void background(Task<?> t, String name) {
        Thread thread = new Thread(t, name);
        thread.setDaemon(true);
        thread.start();
    }

    // ---- adding, removing, refreshing -------------------------------------------------------------

    void addPublication() {
        if (busy) {
            return;
        }
        URI feed;
        try {
            feed = publications.toAdd(address.getText());
        } catch (FeedProblem p) {
            say(message, BAD, p.getMessage());
            return;
        }
        say(message, null, "Reading " + feed + "\u2026");
        busy(true);
        Task<Feed> t = new Task<>() {
            @Override
            protected Feed call() throws Exception {
                return source.read(feed);
            }
        };
        t.setOnSucceeded(e -> {
            Feed f = t.getValue();
            publications.add(f);
            save();
            context.audit(SubstackReaderInfo.ADD_ACTION, Map.of("feed", f.uri().toString(), "name", f.name(),
                    "posts", f.posts().size()));
            address.clear();
            say(message, GOOD, "Added " + f.name() + ", with " + posts(f.posts().size()) + ".");
            toast(DToast::success, "Added " + f.name());
            showPublications();
            showPosts();
            busy(false);
        });
        t.setOnFailed(e -> {
            Throwable x = t.getException();
            say(message, BAD, x instanceof FeedProblem p ? p.getMessage()
                    : "Couldn't read " + feed + (x == null ? "." : ": " + x.getMessage()));
            busy(false);
        });
        task = t;
        background(t, "dframework-substack-add");
    }

    void refresh() {
        if (busy || publications.list().isEmpty()) {
            return;
        }
        List<URI> feeds = publications.feeds();
        say(message, null, "Reading " + feeds.size() + (feeds.size() == 1 ? " feed" : " feeds") + "\u2026");
        busy(true);
        Task<Map<URI, Object>> t = new Task<>() {
            @Override
            protected Map<URI, Object> call() {
                Map<URI, Object> got = new LinkedHashMap<>();
                for (URI f : feeds) {
                    try {
                        got.put(f, source.read(f));
                    } catch (FeedProblem p) {
                        got.put(f, p.getMessage());
                    }
                }
                return got;
            }
        };
        t.setOnSucceeded(e -> {
            Map<URI, Object> got = t.getValue();
            List<String> problems = new ArrayList<>();
            got.forEach((f, r) -> {
                if (r instanceof Feed feed) {
                    publications.update(feed);
                } else {
                    publications.failed(f, (String) r);
                    problems.add((String) r);
                }
            });
            save();
            context.audit(SubstackReaderInfo.REFRESH_ACTION, Map.of("feeds", got.size(),
                    "answered", got.size() - problems.size()));
            say(message, problems.isEmpty() ? null : BAD, String.join("\n", problems));
            showPublications();
            showPosts();
            busy(false);
        });
        t.setOnFailed(e -> {
            say(message, BAD, t.getException() == null ? "The feeds couldn't be read." : t.getException().getMessage());
            busy(false);
        });
        task = t;
        background(t, "dframework-substack-refresh");
    }

    void removeChosen() {
        Publications.Publication p = publicationTable.getSelectionModel().getSelectedItem();
        if (busy || p == null) {
            return;
        }
        publications.remove(p.feed());
        save();
        context.audit(SubstackReaderInfo.REMOVE_ACTION, Map.of("feed", p.feed().toString(), "name", p.name()));
        say(message, null, "Removed " + p.name() + ".");
        showPublications();
        showPosts();
    }

    void setShown(URI feed, boolean shown) {
        publications.setHidden(feed, !shown);
        save();
        showPublications();
        showPosts();
    }

    private void save() {
        publications.save(context.preferences());
    }

    private void busy(boolean on) {
        busy = on;
        add.setDisable(on);
        showButtons();
    }

    private void showButtons() {
        remove.setDisable(busy || publicationTable.getSelectionModel().getSelectedItem() == null);
        refresh.setDisable(busy || publications.list().isEmpty());
    }

    boolean isBusy() {
        return busy;
    }

    void dispose() {
        if (task != null) {
            task.cancel(true);
        }
    }

    // ---- the lists ---------------------------------------------------------------------------------

    void clearSubject() {
        subject.clear();
        subject.requestFocus();
    }

    private void showPublications() {
        Publications.Publication chosen = publicationTable.getSelectionModel().getSelectedItem();
        publicationTable.getItems().setAll(publications.list());
        if (chosen != null) {
            publications.find(chosen.feed()).ifPresent(p -> publicationTable.getSelectionModel().select(p));
        }
        showButtons();
    }

    private void showPosts() {
        Post chosen = postTable.getSelectionModel().getSelectedItem();
        List<Post> posts = publications.posts();
        postTable.getItems().setAll(posts);
        postsEmpty.setText(publications.list().isEmpty() ? "Add a publication to see its posts here."
                : !publications.subject().isEmpty() ? "No post mentions \"" + publications.subject() + "\"."
                : "No posts to show. Hidden publications' posts aren't listed.");
        if (chosen != null && posts.contains(chosen)) {
            postTable.getSelectionModel().select(chosen);
        } else {
            showChosenPost();
        }
    }

    private void showChosenPost() {
        Post p = postTable.getSelectionModel().getSelectedItem();
        if (p == null) {
            postText.clear();
            say(postNote, null, "");
            return;
        }
        postText.setText(readable(p));
        postText.positionCaret(0);
        postText.setScrollTop(0);
        say(postNote, null, (p.partial() ? partNote(p) + "\n" : "") + SubstackReaderInfo.NO_COMMENTS);
    }

    /** The post as it's shown: title, who and when, its address, then its text. */
    static String readable(Post p) {
        StringBuilder b = new StringBuilder(p.title()).append('\n');
        List<String> by = new ArrayList<>();
        if (!p.author().isBlank()) {
            by.add(p.author());
        }
        by.add(p.publication());
        p.published().ifPresent(t -> by.add(DATE.format(t.atZone(ZoneId.systemDefault()))));
        b.append(String.join(" \u00b7 ", by)).append('\n');
        if (!p.link().isBlank()) {
            b.append(p.link()).append('\n');
        }
        return b.append('\n').append(p.text()).toString();
    }

    static String partNote(Post p) {
        return "The feed gives only part of this post; the rest isn't in the public feed. It's on the post's page"
                + (p.link().isBlank() ? "." : ": " + p.link());
    }

    private static String posts(int n) {
        return n == 1 ? "1 post" : n + " posts";
    }

    void focusFirst() {
        address.requestFocus();
    }

    void focusAddress() {
        address.requestFocus();
        address.selectAll();
    }

    /** The Show box: ticked shows the publication's posts, unticked hides them, here only. */
    private final class ShowCell extends TableCell<Publications.Publication, Boolean> {

        private final CheckBox box = new CheckBox();

        ShowCell() {
            setAlignment(Pos.CENTER);
            box.setOnAction(e -> {
                Publications.Publication p = getTableRow() == null ? null : getTableRow().getItem();
                if (p != null) {
                    setShown(p.feed(), box.isSelected());
                }
            });
        }

        @Override
        protected void updateItem(Boolean shown, boolean empty) {
            super.updateItem(shown, empty);
            if (empty || shown == null) {
                setGraphic(null);
            } else {
                box.setSelected(shown);
                Publications.Publication p = getTableRow() == null ? null : getTableRow().getItem();
                box.setAccessibleText(p == null ? "Show" : "Show " + p.name());
                setGraphic(box);
            }
        }
    }

    // ---- for tests ---------------------------------------------------------------------------------

    void typeAddress(String a) {
        address.setText(a);
    }

    void typeSubject(String s) {
        subject.setText(s);
    }

    String subjectText() {
        return subject.getText();
    }

    String message() {
        return message.getText();
    }

    List<String> publicationNames() {
        return publications.list().stream().map(Publications.Publication::name).toList();
    }

    int publicationRows() {
        return publicationTable.getItems().size();
    }

    void choosePublication(int row) {
        publicationTable.getSelectionModel().select(row);
    }

    void clickShow(int row, boolean shown) {
        setShown(publicationTable.getItems().get(row).feed(), shown);
    }

    List<String> postTitles() {
        return postTable.getItems().stream().map(Post::title).toList();
    }

    void choosePost(int row) {
        postTable.getSelectionModel().select(row);
    }

    String postText() {
        return postText.getText();
    }

    String postNote() {
        return postNote.getText();
    }

    Button removeButton() {
        return remove;
    }

    Button clearSubjectButton() {
        return clearSubject;
    }
}
