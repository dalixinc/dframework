package com.dframework.substack.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.Serial;
import java.net.URI;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;

import com.dframework.substack.Feed;
import com.dframework.substack.FeedProblem;
import com.dframework.substack.FeedSource;
import com.dframework.substack.Post;
import com.dframework.substack.Publications;
import com.dframework.substack.SubstackReaderInfo;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.util.SwingIcons;

/**
 * Substack RSS reader's screen: the address to add, the publications (each shown or hidden), the subject filter,
 * the posts newest first, and the chosen post as readable text. Feeds are read off the screen's thread.
 */
final class SubstackReaderView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    static final Color GOOD = new Color(0x27AE60);
    static final Color BAD = new Color(0xE0443E);
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK);

    private final transient PluginContext context;
    private final transient FeedSource source;
    private final transient Publications publications;

    private final DTextField address = new DTextField(30);
    private final JButton add = new JButton("Add");
    private final JButton refresh = new JButton("Refresh");
    private final JTextArea message = sentence();
    private final PublicationModel publicationModel = new PublicationModel();
    private final DTable publicationTable = new DTable(publicationModel);
    private final JButton remove = new JButton("Remove");
    private final DTextField subject = new DTextField(18);
    private final JButton clearSubject = new JButton("Clear");
    private final PostModel postModel = new PostModel();
    private final DTable postTable = new DTable(postModel);
    private final JTextArea postText = new JTextArea();
    private final JTextArea postNote = sentence();
    private transient SwingWorker<?, ?> worker;
    private boolean busy;

    SubstackReaderView(PluginContext context, FeedSource source) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.source = source;
        this.publications = Publications.load(context.preferences());
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        address.getAccessibleContext().setAccessibleName("Publication's address");
        address.setToolTipText("A publication's address, such as daleman1.substack.com, its full address, "
                + "or its feed's address. No sign-in: only its public feed is read.");
        add.setToolTipText("Add this publication, if its address answers with a feed");
        refresh.setToolTipText("Read every publication's feed again");
        remove.setToolTipText("Take the chosen publication, and its posts, out of the list");
        subject.getAccessibleContext().setAccessibleName("Subject");
        subject.setToolTipText("Show only the posts with this word, or part of a word, in their title or text. "
                + "Capitals don't matter.");
        clearSubject.setToolTipText("Clear the subject and show every post again");
        clearSubject.getAccessibleContext().setAccessibleName("Clear subject");
        postText.setEditable(false);
        postText.setLineWrap(true);
        postText.setWrapStyleWord(true);
        postText.setMargin(new java.awt.Insets(8, 10, 8, 10));
        postText.getAccessibleContext().setAccessibleName("Post");
        postTable.setEmptyText("Add a publication to see its posts here.");
        publicationTable.setEmptyText("No publications yet. Type one's address above and press Add.");
        publicationTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        postTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        publicationTable.getColumnModel().getColumn(0).setMaxWidth(60);
        publicationTable.getColumnModel().getColumn(2).setMaxWidth(60);
        postTable.getColumnModel().getColumn(0).setPreferredWidth(90);
        postTable.getColumnModel().getColumn(0).setMaxWidth(110);
        postTable.getColumnModel().getColumn(1).setPreferredWidth(130);
        postTable.getColumnModel().getColumn(2).setPreferredWidth(340);

        JPanel addRow = new JPanel(new BorderLayout(6, 0));
        addRow.add(new JLabel("Publication"), BorderLayout.WEST);
        addRow.add(address, BorderLayout.CENTER);
        JPanel addButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        addButtons.add(add);
        addButtons.add(refresh);
        addRow.add(addButtons, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(addRow, BorderLayout.NORTH);
        top.add(message, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        JPanel left = new JPanel(new BorderLayout(0, 4));
        left.add(new JLabel("Publications"), BorderLayout.NORTH);
        left.add(new JScrollPane(publicationTable), BorderLayout.CENTER);
        JPanel removeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        removeRow.add(remove);
        left.add(removeRow, BorderLayout.SOUTH);

        JPanel subjectRow = new JPanel(new BorderLayout(6, 0));
        subjectRow.add(new JLabel("Subject"), BorderLayout.WEST);
        subjectRow.add(subject, BorderLayout.CENTER);
        subjectRow.add(clearSubject, BorderLayout.EAST);
        JPanel posts = new JPanel(new BorderLayout(0, 4));
        posts.add(subjectRow, BorderLayout.NORTH);
        posts.add(new JScrollPane(postTable), BorderLayout.CENTER);
        JPanel reader = new JPanel(new BorderLayout(0, 4));
        reader.add(new JScrollPane(postText), BorderLayout.CENTER);
        reader.add(postNote, BorderLayout.SOUTH);
        JSplitPane right = new JSplitPane(JSplitPane.VERTICAL_SPLIT, posts, reader);
        right.setResizeWeight(0.4);
        right.setBorder(BorderFactory.createEmptyBorder());
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.25);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, BorderLayout.CENTER);

        add.addActionListener(e -> addPublication());
        address.addActionListener(e -> addPublication());
        refresh.addActionListener(e -> refresh());
        remove.addActionListener(e -> removeChosen());
        clearSubject.addActionListener(e -> clearSubject());
        subject.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });
        publicationTable.getSelectionModel().addListSelectionListener(e -> showButtons());
        postTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showChosenPost();
            }
        });

        showPublications();
        showPosts();
        busy(false);
        if (!publications.list().isEmpty()) {
            refresh();
        }
    }

    void applyIcons() {
        add.setIcon(SwingIcons.small("add", 16).orElse(null));
        refresh.setIcon(SwingIcons.small("refresh", 16).orElse(null));
        remove.setIcon(SwingIcons.small("remove", 16).orElse(null));
        clearSubject.setIcon(SwingIcons.small("clear", 16).orElse(null));
    }

    @Override
    public void addNotify() {
        super.addNotify();
        applyIcons();
    }

    static JTextArea sentence() {
        JTextArea t = new JTextArea();
        t.setEditable(false);
        t.setFocusable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setOpaque(false);
        t.setBorder(BorderFactory.createEmptyBorder());
        t.setFont(new JLabel().getFont());
        t.setVisible(false);
        return t;
    }

    private static void say(JTextArea t, Color colour, String text) {
        t.setForeground(colour == null ? new JLabel().getForeground() : colour);
        t.setText(text);
        t.setVisible(!text.isBlank());
    }

    private void toast(java.util.function.BiFunction<java.awt.Component, String, DToast> kind, String text) {
        if (SwingUtilities.getWindowAncestor(this) != null && isShowing()) {
            kind.apply(this, text);
        }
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
        worker = new SwingWorker<Feed, Void>() {
            @Override
            protected Feed doInBackground() throws Exception {
                return source.read(feed);
            }

            @Override
            protected void done() {
                try {
                    Feed f = get();
                    publications.add(f);
                    save();
                    context.audit(SubstackReaderInfo.ADD_ACTION, Map.of("feed", f.uri().toString(), "name", f.name(),
                            "posts", f.posts().size()));
                    address.setText("");
                    say(message, GOOD, "Added " + f.name() + ", with " + posts(f.posts().size()) + ".");
                    toast(DToast::success, "Added " + f.name());
                    showPublications();
                    showPosts();
                } catch (ExecutionException e) {
                    say(message, BAD, e.getCause() instanceof FeedProblem p ? p.getMessage()
                            : "Couldn't read " + feed + ": " + e.getCause().getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.CancellationException e) {
                    // closed
                }
                busy(false);
            }
        };
        worker.execute();
    }

    void refresh() {
        if (busy || publications.list().isEmpty()) {
            return;
        }
        List<URI> feeds = publications.feeds();
        say(message, null, "Reading " + feeds.size() + (feeds.size() == 1 ? " feed" : " feeds") + "\u2026");
        busy(true);
        worker = new SwingWorker<Map<URI, Object>, Void>() {
            @Override
            protected Map<URI, Object> doInBackground() {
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

            @Override
            protected void done() {
                try {
                    Map<URI, Object> got = get();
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
                    say(message, problems.isEmpty() ? null : BAD, problems.isEmpty() ? ""
                            : String.join("\n", problems));
                    showPublications();
                    showPosts();
                } catch (ExecutionException e) {
                    say(message, BAD, e.getCause().getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.CancellationException e) {
                    // closed
                }
                busy(false);
            }
        };
        worker.execute();
    }

    void removeChosen() {
        int row = publicationTable.getSelectedRow();
        if (busy || row < 0) {
            return;
        }
        Publications.Publication p = publicationModel.at(publicationTable.convertRowIndexToModel(row));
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
        add.setEnabled(!on);
        refresh.setEnabled(!on && !publications.list().isEmpty());
        showButtons();
    }

    private void showButtons() {
        remove.setEnabled(!busy && publicationTable.getSelectedRow() >= 0);
        refresh.setEnabled(!busy && !publications.list().isEmpty());
    }

    boolean isBusy() {
        return busy;
    }

    void dispose() {
        if (worker != null) {
            worker.cancel(true);
        }
    }

    // ---- the lists ---------------------------------------------------------------------------------

    void clearSubject() {
        subject.setText("");
        subject.requestFocusInWindow();
    }

    private void filter() {
        publications.setSubject(subject.getText());
        showPosts();
    }

    private void showPublications() {
        publicationModel.show(publications.list());
        showButtons();
    }

    private void showPosts() {
        Post chosen = chosenPost();
        List<Post> posts = publications.posts();
        postModel.show(posts);
        postTable.setEmptyText(publications.list().isEmpty() ? "Add a publication to see its posts here."
                : !publications.subject().isEmpty() ? "No post mentions \"" + publications.subject() + "\"."
                : "No posts to show. Hidden publications' posts aren't listed.");
        int again = chosen == null ? -1 : posts.indexOf(chosen);
        if (again >= 0) {
            int view = postTable.convertRowIndexToView(again);
            postTable.getSelectionModel().setSelectionInterval(view, view);
        } else {
            showChosenPost();
        }
    }

    private Post chosenPost() {
        int row = postTable.getSelectedRow();
        return row < 0 ? null : postModel.at(postTable.convertRowIndexToModel(row));
    }

    private void showChosenPost() {
        Post p = chosenPost();
        if (p == null) {
            postText.setText("");
            say(postNote, null, "");
            return;
        }
        postText.setText(readable(p));
        postText.setCaretPosition(0);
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
        address.requestFocusInWindow();
    }

    void focusAddress() {
        address.requestFocusInWindow();
        address.selectAll();
    }

    // ---- table models ------------------------------------------------------------------------------

    private final class PublicationModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private transient List<Publications.Publication> rows = List.of();

        void show(List<Publications.Publication> list) {
            rows = list;
            fireTableDataChanged();
        }

        Publications.Publication at(int row) {
            return rows.get(row);
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return 3;
        }

        @Override
        public String getColumnName(int column) {
            return switch (column) {
                case 0 -> "Show";
                case 1 -> "Publication";
                default -> "Posts";
            };
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return column == 0;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Publications.Publication p = rows.get(row);
            return switch (column) {
                case 0 -> !p.hidden();
                case 1 -> p.name() + publications.problem(p.feed()).map(x -> " (couldn't be read)").orElse("");
                default -> publications.postCount(p.feed()).map(String::valueOf).orElse("\u2013");
            };
        }

        @Override
        public void setValueAt(Object value, int row, int column) {
            if (column == 0 && value instanceof Boolean shown) {
                setShown(rows.get(row).feed(), shown);
            }
        }
    }

    private static final class PostModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private transient List<Post> rows = List.of();

        void show(List<Post> list) {
            rows = list;
            fireTableDataChanged();
        }

        Post at(int row) {
            return rows.get(row);
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return 3;
        }

        @Override
        public String getColumnName(int column) {
            return switch (column) {
                case 0 -> "Date";
                case 1 -> "Publication";
                default -> "Title";
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            Post p = rows.get(row);
            return switch (column) {
                case 0 -> p.published().map(t -> DATE.format(t.atZone(ZoneId.systemDefault()))).orElse("");
                case 1 -> p.publication();
                default -> p.title() + (p.partial() ? "  (part)" : "");
            };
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
        return publicationTable.getRowCount();
    }

    void choosePublication(int row) {
        publicationTable.getSelectionModel().setSelectionInterval(row, row);
    }

    void clickShow(int row, boolean shown) {
        publicationTable.setValueAt(shown, row, 0);
    }

    List<String> postTitles() {
        List<String> t = new ArrayList<>();
        for (int r = 0; r < postTable.getRowCount(); r++) {
            t.add(postModel.at(postTable.convertRowIndexToModel(r)).title());
        }
        return t;
    }

    void choosePost(int row) {
        postTable.getSelectionModel().setSelectionInterval(row, row);
    }

    String postText() {
        return postText.getText();
    }

    String postNote() {
        return postNote.getText();
    }

    JButton removeButton() {
        return remove;
    }

    JButton clearSubjectButton() {
        return clearSubject;
    }
}
