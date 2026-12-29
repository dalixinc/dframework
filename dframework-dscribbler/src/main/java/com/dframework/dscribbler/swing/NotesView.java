package com.dframework.dscribbler.swing;

import com.dframework.dscribbler.Entry;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Hit;
import com.dframework.dscribbler.NotesDesk;
import com.dframework.dscribbler.Pictures;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.menu.DContextMenu;
import com.dframework.swing.util.SwingIcons;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import javax.swing.undo.UndoManager;

/**
 * DScribbler's one screen: the notebooks and the chosen one's sections, then the chosen section's pages, then the page.
 * While there's something in Search, the pages it finds take the place of the section's pages.
 */
final class NotesView extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final Color BAD = new Color(0xE0443E);
    private static final String PAGES = "pages";
    private static final String RESULTS = "results";

    /** Something that may fail to write a file. */
    private interface Work {
        void run() throws IOException;
    }

    private final transient NotesDesk desk;
    final JTextField search = new JTextField();
    final JList<Entry> notebooks = list("Notebooks");
    final JList<Entry> sections = list("Sections");
    final JList<Entry> pages = list("Pages");
    final JList<Hit> results = new JList<>(new DefaultListModel<>());
    final JTextField title = new JTextField();
    final PageText body;
    final JLabel status = new JLabel(" ");
    private final JLabel found = new JLabel(" ");
    private final CardLayout cards = new CardLayout();
    private final JPanel middle = new JPanel(cards);
    private final JButton addSection;
    private final JButton addPage;
    private final Timer saveSoon;
    private final transient UndoManager undo = new UndoManager();
    private boolean drawing;

    /** Asks for a name: what's asked, and the name to start with. Null if cancelled. A seam for tests. */
    transient BiFunction<String, String, String> askName = (what, start) ->
            (String) JOptionPane.showInputDialog(this, what, "DScribbler", JOptionPane.PLAIN_MESSAGE, null, null, start);

    /** Asks before a delete. A seam for tests. */
    transient Predicate<String> confirm = question -> ask(question, "Delete");

    /** Asks before a picture is taken off the page. A seam for tests. */
    transient Predicate<String> confirmRemove = question -> ask(question, "Remove");

    private boolean ask(String question, String yes) {
        return JOptionPane.showOptionDialog(this, question, yes, JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, new Object[] {yes, "Cancel"}, "Cancel") == 0;
    }

    NotesView(NotesDesk desk) {
        super(new BorderLayout(0, 8));
        this.desk = desk;
        body = new PageText(desk);
        body.confirm = count -> confirmRemove.test(Pictures.removeQuestion(count));
        body.problem = message -> say("Couldn't paste: " + message, true);
        DContextMenu.addItems(body, (target, point) -> {
            int at = point == null ? -1 : body.pictureAt(point);
            if (at < 0 || !body.isEnabled()) {
                return List.of();
            }
            JMenuItem remove = new JMenuItem("Remove picture\u2026");
            remove.addActionListener(e -> body.removePicture(at));
            return List.of(remove);
        });
        setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        saveSoon = new Timer(NotesDesk.SAVE_AFTER_MILLIS, e -> save());
        saveSoon.setRepeats(false);

        search.putClientProperty("JTextField.placeholderText", "Search the titles and text of every page");
        search.putClientProperty("JTextField.showClearButton", true);
        search.getAccessibleContext().setAccessibleName("Search");
        JPanel top = new JPanel(new BorderLayout(8, 0));
        JLabel searchLabel = new JLabel("Search");
        withIcon(() -> searchLabel.setIcon(SwingIcons.small("search", 16).orElse(null)));
        top.add(searchLabel, BorderLayout.WEST);
        top.add(search, BorderLayout.CENTER);
        top.add(HelpWindow.button(Help.DECK), BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        addSection = button("add", "+", "New section", this::addSection);
        addPage = button("add", "+", "New page", this::addPage);
        JPanel left = new JPanel(new GridLayout(2, 1, 0, 8));
        left.add(column("Notebooks", notebooks, button("add", "+", "New notebook", this::addNotebook)));
        left.add(column("Sections", sections, addSection));

        results.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        results.setCellRenderer(new HitRenderer());
        results.getAccessibleContext().setAccessibleName("Search results");
        JPanel resultsColumn = new JPanel(new BorderLayout(0, 4));
        found.setFont(found.getFont().deriveFont(Font.BOLD));
        found.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        resultsColumn.add(found, BorderLayout.NORTH);
        resultsColumn.add(new JScrollPane(results, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.CENTER);
        middle.add(column("Pages", pages, addPage), PAGES);
        middle.add(resultsColumn, RESULTS);

        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() * 1.4f));
        title.putClientProperty("JTextField.placeholderText", "Title");
        title.getAccessibleContext().setAccessibleName("Title");
        body.setFont(title.getFont().deriveFont(Font.PLAIN, search.getFont().getSize2D() * 1.1f));
        body.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        body.getAccessibleContext().setAccessibleName("Text");
        JPanel page = new JPanel(new BorderLayout(0, 6));
        page.add(title, BorderLayout.NORTH);
        // The bar is always there: if it came and went, a picture that fits the width would change size with it.
        page.add(new JScrollPane(body, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.CENTER);
        page.add(status, BorderLayout.SOUTH);

        left.setMinimumSize(new Dimension(130, 80));
        middle.setMinimumSize(new Dimension(130, 80));
        page.setMinimumSize(new Dimension(220, 80));
        add(split(left, split(middle, page, 200), 170), BorderLayout.CENTER);

        wireUp();
        draw();
    }

    private static JSplitPane split(Component a, Component b, int at) {
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, a, b);
        split.setDividerLocation(at);
        split.setResizeWeight(0);
        split.setContinuousLayout(true);
        split.setBorder(null);
        return split;
    }

    private static JList<Entry> list(String name) {
        JList<Entry> list = new JList<>(new DefaultListModel<>());
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.getAccessibleContext().setAccessibleName(name);
        DefaultListCellRenderer plain = new DefaultListCellRenderer();
        plain.putClientProperty("html.disable", true);   // a name such as <html> is only a name
        list.setCellRenderer(plain);
        return list;
    }

    /** Sets an icon now, and again when the theme or the icon set changes. */
    private static void withIcon(Runnable set) {
        set.run();
        SwingIcons.onChange(set);
    }

    /** @param text what it says when the icon set, Classic, has no such icon */
    private static JButton button(String icon, String text, String tip, Runnable action) {
        JButton button = new JButton();
        button.setToolTipText(tip);
        button.getAccessibleContext().setAccessibleName(tip);
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.setMargin(new Insets(3, 3, 3, 3));   // or Metal and Kunststoff leave no room for the heading
        withIcon(() -> {
            button.setIcon(SwingIcons.small(icon, 16).orElse(null));
            button.setText(button.getIcon() == null ? text : null);
        });
        button.addActionListener(e -> action.run());
        return button;
    }

    /** A list under its heading, with New, Rename and Delete beside the heading, and F2 and Delete in the list. */
    private JPanel column(String heading, JList<Entry> list, JButton add) {
        String one = heading.substring(0, heading.length() - 1).toLowerCase(java.util.Locale.ROOT);
        Runnable renaming = () -> rename(list.getSelectedValue());
        Runnable deleting = () -> delete(list.getSelectedValue());
        JButton rename = button("edit", "Aa", "Rename this " + one + " (F2)", renaming);
        JButton delete = button("delete", "\u00d7", "Delete this " + one + " (Delete)", deleting);
        list.addListSelectionListener(e -> {
            rename.setEnabled(list.getSelectedValue() != null);
            delete.setEnabled(list.getSelectedValue() != null);
        });
        rename.setEnabled(false);
        delete.setEnabled(false);
        key(list, KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), renaming);
        key(list, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), deleting);

        JLabel label = new JLabel(heading);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        label.setLabelFor(list);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
        buttons.add(add);
        buttons.add(rename);
        buttons.add(delete);
        JPanel head = new JPanel(new BorderLayout());
        head.add(label, BorderLayout.CENTER);
        head.add(buttons, BorderLayout.EAST);
        JPanel column = new JPanel(new BorderLayout(0, 4));
        column.add(head, BorderLayout.NORTH);
        column.add(new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.CENTER);
        return column;
    }

    private static void key(javax.swing.JComponent on, KeyStroke stroke, Runnable action) {
        on.getInputMap().put(stroke, stroke.toString());
        on.getActionMap().put(stroke.toString(), new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void wireUp() {
        for (JList<Entry> list : List.of(notebooks, sections, pages)) {
            list.addListSelectionListener(e -> {
                if (!drawing && !e.getValueIsAdjusting() && list.getSelectedValue() != null) {
                    attempt(() -> desk.choose(list.getSelectedValue()));
                }
            });
        }
        results.addListSelectionListener(e -> {
            if (!drawing && !e.getValueIsAdjusting() && results.getSelectedValue() != null) {
                attempt(() -> desk.choose(results.getSelectedValue().page()));
            }
        });
        onEdit(search, this::showResults);
        key(search, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), () -> search.setText(""));
        onEdit(title, this::typed);
        onEdit(body, this::typed);
        title.addActionListener(e -> body.requestFocusInWindow());
        body.getDocument().addUndoableEditListener(e -> {
            if (!drawing) {
                undo.addEdit(e.getEdit());
            }
        });
        int menu = InputEvent.CTRL_DOWN_MASK;
        if (System.getProperty("os.name").startsWith("Mac")) {
            menu = InputEvent.META_DOWN_MASK;
        }
        key(body, KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu), () -> {
            if (undo.canUndo()) {
                body.quietly(undo::undo);
            }
        });
        key(body, KeyStroke.getKeyStroke(KeyEvent.VK_Y, menu), () -> {
            if (undo.canRedo()) {
                body.quietly(undo::redo);
            }
        });
    }

    private static void onEdit(JTextComponent field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // Only the look has changed, not the text.
            }
        });
    }

    // ---- behaviour ------------------------------------------------------------------------

    private void typed() {
        if (!drawing) {
            desk.type(title.getText(), body.getText());
            say("Saving\u2026", false);
            saveSoon.restart();
        }
    }

    /** Saves what's typed now. */
    void save() {
        saveSoon.stop();
        try {
            desk.save();
            say(desk.page() == null ? " " : "Saved", false);
            pages.repaint();   // its title may have changed
            results.repaint();
        } catch (IOException e) {
            say("Couldn't save this page: " + e.getMessage(), true);
        }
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
        status.setForeground(bad ? BAD : javax.swing.UIManager.getColor("Label.disabledForeground"));
    }

    private void draw() {
        drawing = true;
        try {
            fill(notebooks, desk.notebooks(), desk.notebook());
            fill(sections, desk.sections(), desk.section());
            fill(pages, desk.pages(), desk.page());
            boolean any = desk.page() != null;
            boolean other = body.getClientProperty("page") != desk.page();
            if (other || !title.getText().equals(desk.title())) {
                title.setText(desk.title());
            }
            if (other || !body.getText().equals(desk.body())) {
                body.setText(desk.body());
                body.setCaretPosition(0);
                undo.discardAllEdits();
            }
            body.putClientProperty("page", desk.page());
            title.setEnabled(any);
            body.setEnabled(any);
            addSection.setEnabled(desk.notebook() != null);
            addPage.setEnabled(desk.section() != null);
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

    private static void fill(JList<Entry> list, List<? extends Entry> entries, Entry chosen) {
        DefaultListModel<Entry> model = (DefaultListModel<Entry>) list.getModel();
        if (!java.util.Collections.list(model.elements()).equals(entries)) {
            model.clear();
            model.addAll(entries);
        }
        if (chosen == null) {
            list.clearSelection();
        } else {
            list.setSelectedValue(chosen, true);
        }
        list.repaint();
    }

    private void showResults() {
        String query = search.getText();
        if (query.isBlank()) {
            cards.show(middle, PAGES);
            return;
        }
        attempt(() -> {
            List<Hit> hits = desk.search(query);
            drawing = true;
            DefaultListModel<Hit> model = (DefaultListModel<Hit>) results.getModel();
            model.clear();
            model.addAll(hits);
            drawing = false;
            found.setText(NotesDesk.found(hits));
            cards.show(middle, RESULTS);
        });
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
        search.setText("");
        attempt(desk::addPage);
        title.requestFocusInWindow();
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

    /** Takes a name. */
    private interface Naming {
        void run(String name) throws IOException;
    }

    private void named(String question, String start, Naming work) {
        String name = askName.apply(question, start);
        if (name != null && !name.isBlank()) {
            attempt(() -> work.run(name));
        }
    }

    void focusSearch() {
        search.requestFocusInWindow();
        search.selectAll();
    }

    void focusPage() {
        body.requestFocusInWindow();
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
    private static final class HitRenderer extends DefaultListCellRenderer {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                boolean focused) {
            Hit hit = (Hit) value;
            int width = Math.max(100, list.getWidth() - 24);
            String text = "<html><body style='width:" + width * 3 / 4 + "px'><b>" + escape(hit.page().label())
                    + "</b><br><i>" + escape(hit.where()) + "</i>"
                    + (hit.extract().isEmpty() ? "" : "<br>" + escape(hit.extract())) + "</body></html>";
            super.getListCellRendererComponent(list, text, index, selected, focused);
            setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
            return this;
        }

        private static String escape(String text) {
            return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }
}
