package com.dframework.builder.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.DropMode;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.Connector;
import com.dframework.builder.ConnectorKind;
import com.dframework.builder.DesignCheck;
import com.dframework.builder.DesignDraft;
import com.dframework.builder.DesignException;
import com.dframework.builder.DesignFile;
import com.dframework.builder.DesignStore;
import com.dframework.builder.Examples;
import com.dframework.builder.Property;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.util.SwingIcons;

/**
 * Cartridge Builder's screen. On the Design tab: the palette of widgets on the left, the page in the middle, where
 * they're dropped and dragged into order, and on the right what can be set on the selected widget, the connectors
 * and the Cartridge itself. Under the page, what's left to finish. The Try it tab runs what's been built.
 */
final class BuilderView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The name property, which widgets and connectors have as well as their own. */
    private static final Property NAME = new Property("id", "Name", Property.Type.TEXT, "", List.of(),
            "What connectors and buttons call it. Press Enter to rename it, and everything that uses it.");

    /** Asks whether unsaved changes may be thrown away; tests answer for the person. */
    interface Confirm {
        boolean discard(Component owner, String question);
    }

    private final transient PluginContext context;
    /** The design as it was last opened from or saved to its file, or {@code null} if it hasn't been. */
    private transient CartridgeDesign lastSaved;
    private final transient DesignStore store;
    private final transient CartridgeEngine engine;
    private final transient DesignDraft draft = new DesignDraft(Examples.bookFinder());
    private transient Confirm confirm = (owner, question) -> JOptionPane.showConfirmDialog(owner, question,
            BuilderInfo.NAME, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    private transient Path file;

    private final JTabbedPane modes = new JTabbedPane();
    private final JList<WidgetKind> palette = new JList<>(WidgetKind.values());
    private final DefaultListModel<Widget> pageModel = new DefaultListModel<>();
    private final JList<Widget> page = new JList<>(pageModel);
    private final transient PageRenderer renderer = new PageRenderer();
    private final DefaultListModel<Connector> connectorModel = new DefaultListModel<>();
    private final JList<Connector> connectors = new JList<>(connectorModel);
    private final PropertySheet widgetSheet = new PropertySheet();
    private final PropertySheet connectorSheet = new PropertySheet();
    private final PropertySheet cartridgeSheet = new PropertySheet();
    private final JTabbedPane sheets = new JTabbedPane();
    private final JTextArea problems = new JTextArea(3, 30);
    private final JLabel saved = new JLabel();
    private final JPanel tryIt = new JPanel(new BorderLayout());
    private transient CartridgeView running;
    private boolean syncing;

    BuilderView(PluginContext context, DesignStore store, CartridgeEngine engine) {
        super(new BorderLayout());
        this.context = context;
        this.store = store;
        this.engine = engine;

        add(toolbar(), BorderLayout.NORTH);

        palette.setCellRenderer(new DefaultListCellRenderer() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                WidgetKind kind = (WidgetKind) value;
                setText(kind.label());
                setIcon(SwingIcons.small(kind.iconId(), 20).orElse(null));
                setToolTipText(kind.description());
                setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
                return this;
            }
        });
        palette.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        palette.setDragEnabled(true);
        palette.setTransferHandler(PageTransfer.palette());
        palette.getAccessibleContext().setAccessibleName("Widgets");
        palette.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    addSelected();
                }
            }
        });
        key(palette, "ENTER", "add", this::addSelected);

        page.setCellRenderer(renderer);
        page.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        page.setDragEnabled(true);
        page.setDropMode(DropMode.INSERT);
        page.setTransferHandler(PageTransfer.page(draft, this::select));
        page.getAccessibleContext().setAccessibleName("The page");
        page.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !syncing) {
                showWidget();
            }
        });
        key(page, "DELETE", "remove", this::removeSelected);
        key(page, "alt UP", "up", () -> moveSelected(-1));
        key(page, "alt DOWN", "down", () -> moveSelected(1));
        JScrollPane pageScroll = new JScrollPane(page);
        pageScroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                page.setFixedCellWidth(Math.max(200, pageScroll.getViewport().getWidth() - 2));
            }
        });

        problems.setEditable(false);
        problems.setLineWrap(true);
        problems.setWrapStyleWord(true);
        problems.getAccessibleContext().setAccessibleName("What's left to finish");
        JPanel middle = new JPanel(new BorderLayout(0, 4));
        JLabel hint = new JLabel("The page. Drag widgets here from the left, and drag them into order.");
        hint.setEnabled(false);
        middle.add(hint, BorderLayout.NORTH);
        middle.add(pageScroll, BorderLayout.CENTER);
        middle.add(new JScrollPane(problems), BorderLayout.SOUTH);
        middle.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        JPanel left = new JPanel(new BorderLayout(0, 4));
        JLabel widgets = new JLabel("Widgets");
        left.add(widgets, BorderLayout.NORTH);
        left.add(new JScrollPane(palette), BorderLayout.CENTER);
        left.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 0));
        left.setMinimumSize(new Dimension(120, 100));

        sheets.addTab("Widget", sheetScroll(widgetSheet));
        sheets.addTab("Connectors", connectorsTab());
        sheets.addTab("Cartridge", sheetScroll(cartridgeSheet));
        sheets.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        sheets.setPreferredSize(new Dimension(285, 300));
        middle.setPreferredSize(new Dimension(300, 300));
        sheets.setMinimumSize(new Dimension(220, 100));

        JSplitPane right = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, middle, sheets);
        right.setResizeWeight(1);
        right.setBorder(BorderFactory.createEmptyBorder());
        JSplitPane design = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        design.setDividerLocation(150);
        // The sheets start as wide as they need; the page has the rest, and grows with the window.
        right.addComponentListener(new ComponentAdapter() {
            private boolean placed;

            @Override
            public void componentResized(ComponentEvent e) {
                if (!placed && right.getWidth() > 0) {
                    placed = true;
                    right.setDividerLocation(Math.max(260, right.getWidth() - 295));
                }
            }
        });
        design.setBorder(BorderFactory.createEmptyBorder());

        modes.addTab("Design", design);
        modes.addTab("Try it", tryIt);
        modes.addChangeListener(e -> {
            if (modes.getSelectedComponent() == tryIt) {
                tryIt();
            }
        });
        add(modes, BorderLayout.CENTER);

        draft.onChange(this::sync);
        sync();
        showConnector();
        showWidget();
    }

    // What the tests and the command palette use.

    DesignDraft draft() {
        return draft;
    }

    JList<Widget> page() {
        return page;
    }

    JList<WidgetKind> palette() {
        return palette;
    }

    String problems() {
        return problems.getText();
    }

    Optional<CartridgeView> running() {
        return Optional.ofNullable(running);
    }

    void confirmWith(Confirm answer) {
        this.confirm = answer;
    }

    /** Starts a new, empty design, if unsaved changes may be thrown away. */
    void newDesign() {
        if (mayDiscard()) {
            file = null;
            lastSaved = null;
            draft.replace(CartridgeDesign.blank());
            modes.setSelectedIndex(0);
            sheets.setSelectedIndex(2);
        }
    }

    /** Starts from {@code design}, such as an example, if unsaved changes may be thrown away. */
    void open(CartridgeDesign design, Path from) {
        if (mayDiscard()) {
            file = from;
            lastSaved = from == null ? null : design;
            draft.replace(design);
            select(-1);
            modes.setSelectedIndex(0);
        }
    }

    /** Saves the design: where it was opened from, or in the Cartridges folder, as its id. */
    Optional<Path> save() {
        CartridgeDesign d = draft.design();
        try {
            Path where;
            if (file != null && !file.toAbsolutePath().getParent().equals(store.folder().toAbsolutePath())) {
                DesignFile.save(d, file);
                where = file;
                DToast.success(this, "Saved " + d.name() + " to " + where + ". Only Cartridges saved in "
                        + store.folder() + " go on the Outlook bar.");
            } else {
                boolean wasOnBar = context.canOpen(BuilderInfo.builtId(d.id()));
                where = store.save(d);
                file = where;
                context.findNewPlugins();
                if (!wasOnBar) {
                    DToast.success(this, "Saved " + d.name() + ". It's on the Outlook bar, in " + d.group() + ".");
                } else if (lastSaved != null && lastSaved.id().equals(d.id()) && (!lastSaved.name().equals(d.name())
                        || !lastSaved.group().equals(d.group()) || !lastSaved.icon().equals(d.icon()))) {
                    DToast.success(this, "Saved " + d.name() + ". Its page on the Outlook bar is up to date; its new "
                            + "name, group or icon shows there when DFramework next starts.");
                } else {
                    DToast.success(this, "Saved " + d.name() + ". Its page on the Outlook bar is up to date.");
                }
            }
            lastSaved = d;
            draft.saved();
            return Optional.of(where);
        } catch (DesignException e) {
            DToast.error(this, e.getMessage());
            return Optional.empty();
        }
    }

    /** Shows the Try it tab, running what's built. */
    void showTryIt() {
        modes.setSelectedComponent(tryIt);
    }

    void showDesign() {
        modes.setSelectedIndex(0);
    }

    void dispose() {
        if (running != null) {
            running.dispose();
        }
        engine.close();
    }

    // Building.

    private JToolBar toolbar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(button("New", "new", "Start a new Cartridge, with nothing on its page", this::newDesign));
        JButton examples = button("Examples", "showcase", "Start from an example that works with Connectors Demo's "
                + "samples", null);
        examples.addActionListener(e -> {
            JPopupMenu menu = new JPopupMenu();
            for (CartridgeDesign example : Examples.all()) {
                JMenuItem item = new JMenuItem(example.name() + ": " + example.description());
                item.addActionListener(a -> open(example, null));
                menu.add(item);
            }
            menu.show(examples, 0, examples.getHeight());
        });
        bar.add(examples);
        JButton openButton = button("Open", "open", "Open a Cartridge you've saved", null);
        openButton.addActionListener(e -> openMenu(openButton));
        bar.add(openButton);
        bar.add(button("Save", "save", "Save it in " + store.folder() + ", named by its id", this::save));
        bar.addSeparator();
        bar.add(button("Remove", "remove", "Take the selected widget off the page (Delete)", this::removeSelected));
        bar.add(button("Up", "collapse", "Move the selected widget up (Alt+Up)", () -> moveSelected(-1)));
        bar.add(button("Down", "expand", "Move the selected widget down (Alt+Down)", () -> moveSelected(1)));
        bar.addSeparator();
        bar.add(button("Try it", "run", "Use the Cartridge as it is now", this::showTryIt));
        bar.add(Box.createHorizontalGlue());
        saved.setEnabled(false);
        bar.add(saved);
        return bar;
    }

    private JButton button(String text, String iconId, String tip, Runnable action) {
        JButton b = new JButton(text, SwingIcons.small(iconId, 16).orElse(null));
        b.setToolTipText(tip);
        b.setFocusable(false);
        if (action != null) {
            b.addActionListener(e -> action.run());
        }
        return b;
    }

    private void openMenu(JComponent under) {
        JPopupMenu menu = new JPopupMenu();
        for (DesignStore.Entry entry : store.list()) {
            JMenuItem item = new JMenuItem(entry.readable() ? entry.design().name() + " (" + entry.file().getFileName()
                    + ")" : entry.file().getFileName() + " (can't be read)");
            if (entry.readable()) {
                item.addActionListener(a -> open(entry.design(), entry.file()));
            } else {
                item.setToolTipText(entry.problem());
                item.addActionListener(a -> DToast.error(this, entry.problem()));
            }
            menu.add(item);
        }
        if (menu.getComponentCount() > 0) {
            menu.addSeparator();
        }
        JMenuItem other = new JMenuItem("Another file…");
        other.addActionListener(a -> openFile());
        menu.add(other);
        menu.show(under, 0, under.getHeight());
    }

    private void openFile() {
        JFileChooser chooser = new JFileChooser(store.folder().toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("Cartridge files (.json)", "json"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path chosen = chooser.getSelectedFile().toPath();
        try {
            open(DesignFile.read(chosen), chosen);
        } catch (DesignException e) {
            DToast.error(this, e.getMessage());
        }
    }

    private JComponent connectorsTab() {
        connectors.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        connectors.setCellRenderer(new DefaultListCellRenderer() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                Connector c = (Connector) value;
                setText(c.id() + " · " + c.kind().label());
                setIcon(SwingIcons.small(c.kind().iconId(), 16).orElse(null));
                return this;
            }
        });
        connectors.getAccessibleContext().setAccessibleName("Connectors");
        connectors.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !syncing) {
                showConnector();
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton sql = new JButton("Add SQL");
        sql.setToolTipText("A query on the sample bookshop or a SQLite file. Built Cartridges only read.");
        sql.addActionListener(e -> selectConnector(draft.addConnector(ConnectorKind.SQL)));
        JButton rest = new JButton("Add REST");
        rest.setToolTipText("A request to a web API, such as Connectors Demo's sample API");
        rest.addActionListener(e -> selectConnector(draft.addConnector(ConnectorKind.REST)));
        JButton remove = new JButton("Remove");
        remove.addActionListener(e -> {
            int i = connectors.getSelectedIndex();
            if (i >= 0) {
                draft.removeConnector(i);
                selectConnector(Math.min(i, draft.design().connectors().size() - 1));
            }
        });
        buttons.add(sql);
        buttons.add(rest);
        buttons.add(remove);
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(buttons, BorderLayout.NORTH);
        JScrollPane list = new JScrollPane(connectors);
        list.setPreferredSize(new Dimension(200, 80));
        top.add(list, BorderLayout.CENTER);
        top.setBorder(BorderFactory.createEmptyBorder(6, 4, 0, 4));
        JPanel tab = new JPanel(new BorderLayout());
        tab.add(top, BorderLayout.NORTH);
        tab.add(sheetScroll(connectorSheet), BorderLayout.CENTER);
        return tab;
    }

    // Changing the page.

    private void addSelected() {
        WidgetKind kind = palette.getSelectedValue();
        if (kind != null) {
            int after = page.getSelectedIndex();
            select(draft.add(kind, after < 0 ? -1 : after + 1));
        }
    }

    private void removeSelected() {
        int i = page.getSelectedIndex();
        if (i >= 0) {
            draft.remove(i);
            select(Math.min(i, draft.design().widgets().size() - 1));
        }
    }

    private void moveSelected(int by) {
        int i = page.getSelectedIndex();
        int to = i + by;
        if (i >= 0 && to >= 0 && to < draft.design().widgets().size()) {
            select(draft.move(i, by > 0 ? to + 1 : to));
        }
    }

    private void select(int index) {
        if (index >= 0 && index < pageModel.size()) {
            page.setSelectedIndex(index);
            page.ensureIndexIsVisible(index);
            sheets.setSelectedIndex(0);
        } else {
            page.clearSelection();
        }
        showWidget();
    }

    private void selectConnector(int index) {
        if (index >= 0 && index < connectorModel.size()) {
            connectors.setSelectedIndex(index);
        } else {
            connectors.clearSelection();
        }
        showConnector();
        showWidget();   // its lists of connectors have changed
    }

    // Keeping the screen in step with the draft.

    private void sync() {
        CartridgeDesign d = draft.design();
        syncing = true;
        try {
            renderer.labelWidth(Parts.labelWidth(d.widgets()));
            replaceAll(pageModel, d.widgets(), page);
            replaceAll(connectorModel, d.connectors(), connectors);
        } finally {
            syncing = false;
        }
        List<String> left = DesignCheck.problems(d);
        problems.setText(left.isEmpty() ? "Ready. Press Try it to use it, and Save to keep it."
                : (left.size() == 1 ? "One thing to finish:" : left.size() + " things to finish:") + "\n• "
                        + String.join("\n• ", left));
        problems.setCaretPosition(0);
        saved.setText(draft.isChanged() ? "Not saved  " : file == null ? "" : "Saved  ");
        // The sheet being typed in stays; the others show the change.
        Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        Predicate<JComponent> typing = sheet -> focus != null && SwingUtilities.isDescendingFrom(focus, sheet);
        if (!typing.test(widgetSheet)) {
            showWidget();
        }
        if (!typing.test(connectorSheet)) {
            showConnector();
        }
        if (!typing.test(cartridgeSheet)) {
            showCartridge();
        }
    }

    private static <T> void replaceAll(DefaultListModel<T> model, List<T> items, JList<T> list) {
        int selected = list.getSelectedIndex();
        if (model.size() == items.size()) {
            for (int i = 0; i < items.size(); i++) {
                if (!model.get(i).equals(items.get(i))) {
                    model.set(i, items.get(i));
                }
            }
            return;
        }
        model.clear();
        model.addAll(items);
        if (selected >= 0 && selected < items.size()) {
            list.setSelectedIndex(selected);
        }
    }

    private void showWidget() {
        int i = page.getSelectedIndex();
        List<Widget> widgets = draft.design().widgets();
        if (i < 0 || i >= widgets.size()) {
            widgetSheet.empty(widgets.isEmpty() ? "Drag a widget onto the page to start."
                    : "Select a widget on the page to set it up.");
            return;
        }
        Widget w = widgets.get(i);
        List<Property> shown = new ArrayList<>();
        shown.add(NAME);
        for (Property p : w.kind().properties()) {
            if (relevant(w, p)) {
                shown.add(p);
            }
        }
        widgetSheet.show(w.kind().label() + " " + w.id(), shown, name -> name.equals("id") ? w.id() : w.value(name),
                (name, value) -> {
                    int at = draft.design().widgets().indexOf(draft.design().widget(w.id()).orElse(null));
                    if (at >= 0) {
                        draft.setWidget(at, name, value);
                        if (name.equals("action") || name.equals("id")) {
                            SwingUtilities.invokeLater(this::showWidget);
                        }
                    }
                }, this::choices);
    }

    /** A button shows only what its action uses. */
    private static boolean relevant(Widget w, Property p) {
        if (w.kind() != WidgetKind.BUTTON) {
            return true;
        }
        return switch (p.name()) {
            case "connector", "show" -> w.value("action").equals("run");
            case "message" -> w.value("action").equals("message");
            case "cartridge" -> w.value("action").equals("open");
            default -> true;
        };
    }

    private List<String> choices(Property p) {
        List<String> out = new ArrayList<>();
        out.add("");
        if (p.type() == Property.Type.CONNECTOR) {
            draft.design().connectors().forEach(c -> out.add(c.id()));
        } else {
            draft.design().widgets().stream().filter(w -> p.choices().contains(w.kind().key()))
                    .forEach(w -> out.add(w.id()));
        }
        return out;
    }

    private void showConnector() {
        int i = connectors.getSelectedIndex();
        List<Connector> all = draft.design().connectors();
        if (i < 0 || i >= all.size()) {
            connectorSheet.empty(all.isEmpty() ? "Add a SQL or REST connector for a button to run."
                    : "Select a connector to set it up.");
            return;
        }
        Connector c = all.get(i);
        List<Property> shown = new ArrayList<>();
        shown.add(NAME);
        shown.addAll(c.kind().properties());
        connectorSheet.show(c.kind().label() + " " + c.id(), shown, name -> name.equals("id") ? c.id()
                : c.value(name), (name, value) -> {
                    int at = draft.design().connectors().indexOf(draft.design().connector(c.id()).orElse(null));
                    if (at >= 0) {
                        draft.setConnector(at, name, value);
                        if (name.equals("id")) {
                            SwingUtilities.invokeLater(this::showConnector);
                        }
                    }
                }, this::choices);
    }

    private void showCartridge() {
        CartridgeDesign d = draft.design();
        cartridgeSheet.show("This Cartridge", CartridgeDesign.PROPERTIES, d::value,
                (name, value) -> draft.setCartridge(name, value), this::choices);
    }

    private void tryIt() {
        if (running != null) {
            running.dispose();
        }
        tryIt.removeAll();
        CartridgeDesign d = draft.design();
        List<String> left = DesignCheck.problems(d);
        if (!left.isEmpty()) {
            JLabel note = new JLabel((left.size() == 1 ? "One thing" : left.size() + " things")
                    + " still to finish, on the Design tab. What's done works.");
            note.setIcon(SwingIcons.small("warning", 16).orElse(null));
            note.setBorder(BorderFactory.createEmptyBorder(8, 14, 0, 14));
            tryIt.add(note, BorderLayout.NORTH);
        }
        running = new CartridgeView(d, engine, context);
        tryIt.add(running, BorderLayout.CENTER);
        tryIt.revalidate();
        tryIt.repaint();
    }

    private boolean mayDiscard() {
        return !draft.isChanged() || confirm.discard(this, "Your changes to " + draft.design().name()
                + " aren't saved. Throw them away?");
    }

    private static JScrollPane sheetScroll(PropertySheet sheet) {
        JScrollPane scroll = new JScrollPane(sheet, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    private static void key(JComponent c, String stroke, String name, Runnable action) {
        c.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(stroke), name);
        c.getActionMap().put(name, new AbstractAction() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }
}
