package com.dframework.swing.plugin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.io.Serial;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import com.dframework.core.applet.AppletCheck;
import com.dframework.core.applet.AppletDraft;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.applet.AppletWriter;
import com.dframework.core.applet.MetaCreatorText;
import com.dframework.core.applet.TestRun;
import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.WebBuild;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.json.Json;
import com.dframework.core.plugin.InstalledPlugins;
import com.dframework.core.plugin.PluginInfo;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.util.SwingIcons;
import com.dframework.swing.util.WrappedText;

/**
 * The Meta Creator: builds an applet file, such as {@code applets/disk-doctor.json}, without writing JSON by hand.
 * The bar is on the left, groups and the plugins in each, and the right shows the chosen part, the problems a check
 * found, the file as it will be saved, and the commands that run it.
 *
 * <p>The work is done by {@link AppletDraft}, {@link AppletCheck} and {@link AppletWriter} in core, which the JavaFX
 * {@code FxMetaCreator} shares; this is only the screen. The plugins to choose from are its host's
 * {@link InstalledPlugins}, on or off, since an applet can use one that's off here.
 *
 * <pre>{@code
 * DPluginHost host = new DPluginHost();
 * host.addInstalled(bar, this::show);
 * DMetaCreator creator = new DMetaCreator(host);
 * creator.allowTestRun(MyApp.class);   // optional: a Test run button that starts MyApp --applet file
 * creator.allowExport(() -> web);       // optional: Export App Deck…, with where DFramework Web's build is
 * }</pre>
 */
public final class DMetaCreator extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int DETAILS = 0;
    private static final int PROBLEMS = 1;
    private static final int RUN = 3;

    private final transient InstalledPlugins<DPlugin, DPluginPane> plugins;
    private transient AppletDraft draft = AppletDraft.create("My applet");
    /** Where it was opened from or last saved to, or {@code null} if it hasn't been yet. */
    private transient Path file;
    private boolean changed;
    /** What's being changed on the right: a group, an item, or {@code null}. */
    private transient AppletDraft.Part selected;
    private transient List<AppletCheck.Problem> problems = List.of();
    /** The demo to start for a test run, or {@code null} for no Test run button. */
    private transient Class<?> testRunMain;
    /** Where DFramework Web's build is, for a web export; {@code null} until {@link #allowExport} is called. */
    private transient Supplier<WebBuild> exportWeb;
    /** True while the screen is being filled in, so its fields don't count as changes. */
    private boolean filling;

    private final WrappedText status = new WrappedText("");
    private final DefaultTreeModel bar = new DefaultTreeModel(new DefaultMutableTreeNode());
    private final JTree tree = new JTree(bar);
    private final JComboBox<String> toAdd = new JComboBox<>();
    private final JButton addGroup = new JButton("Add group");
    private final JButton add = new JButton("Add");
    private final JButton again = new JButton("Add again");
    private final JButton remove = new JButton("Remove");
    private final JButton up = new JButton("Up");
    private final JButton down = new JButton("Down");
    private final JButton newApplet = new JButton("New");
    private final JButton open = new JButton("Open…");
    private final JButton save = new JButton("Save");
    private final JButton saveAs = new JButton("Save as…");
    private final JButton check = new JButton("Check");
    private final JButton export = new JButton(ExportText.BUTTON);
    private final JTabbedPane tabs = new JTabbedPane();
    private final JPanel details = new Details();
    private final JScrollPane detailsScroller = new JScrollPane(details, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    /** The part the form on the right was last built for, to know when to scroll to it. */
    private transient AppletDraft.Part shown;
    private final JPanel appletForm = new JPanel(new GridBagLayout());
    private final JPanel partForm = new JPanel(new GridBagLayout());
    private final WrappedText summary = new WrappedText("");
    private final DefaultListModel<AppletCheck.Problem> problemRows = new DefaultListModel<>();
    private final JList<AppletCheck.Problem> problemList = new JList<>(problemRows);
    private final JTextArea preview = new JTextArea();
    private final WrappedText commands = new WrappedText("");
    private final JButton copy = new JButton("Copy");
    private final JButton testRun = new JButton("Test run");

    /** @throws IllegalStateException if {@code host} hasn't had {@link DPluginHost#addInstalled} called */
    public DMetaCreator(DPluginHost host) {
        super(new BorderLayout(0, 8));
        this.plugins = host.getInstalled().orElseThrow(() -> new IllegalStateException("Call addInstalled on the host first"));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (JButton button : List.of(newApplet, open, save, saveAs, check, export)) {
            toolbar.add(button);
        }
        export.setVisible(false);
        export.setToolTipText(ExportText.BUTTON_TIP);
        export.addActionListener(e -> startExport());
        newApplet.addActionListener(e -> startNew());
        open.addActionListener(e -> chooseAndOpen());
        save.addActionListener(e -> save());
        saveAs.addActionListener(e -> saveAs());
        check.addActionListener(e -> {
            check();
            tabs.setSelectedIndex(PROBLEMS);
        });
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(new WrappedText(MetaCreatorText.INTRO), BorderLayout.NORTH);
        top.add(toolbar, BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, barPanel(), tabs());
        split.setDividerLocation(300);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, BorderLayout.CENTER);

        SwingIcons.onChange(this::applyIcons);
        show(draft, null);
    }

    /**
     * Adds a <em>Test run</em> button that starts a saved applet as a program of its own, with {@code main}: a demo's
     * main class, which must run an applet when given {@code --applet} and a file. See {@link TestRun}.
     */
    public void allowTestRun(Class<?> main) {
        this.testRunMain = main;
        testRun.setVisible(true);
        showCommands();
    }

    /**
     * Adds an <em>Export App Deck…</em> button, which makes the App Deck into a zip that runs on its own: see
     * {@link AppDeckExporter}. The desktop kinds use this program's own jars, so it suits a demo, which has every
     * Cartridge.
     *
     * @param web where DFramework Web's build is, asked each time a web export is chosen
     */
    public void allowExport(Supplier<WebBuild> web) {
        this.exportWeb = web;
        export.setVisible(true);
    }

    private void startExport() {
        if (exportWeb == null) {
            return;
        }
        if (AppletCheck.hasErrors(check())) {
            tabs.setSelectedIndex(PROBLEMS);
            DToast.warning(this, ExportText.NOT_EXPORTED);
            return;
        }
        Path folder = file == null ? MetaCreatorText.startingFolder() : file.toAbsolutePath().getParent();
        new DExportDialog(this, draft, changed, plugins.plugins(), exportWeb, folder, problem -> {
            check();
            tabs.setSelectedIndex(PROBLEMS);
            DToast.warning(this, problem.getMessage());
        }).setVisible(true);
    }

    // ---- The bar, on the left

    private JPanel barPanel() {
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.setCellRenderer(new PartRenderer());
        tree.setRowHeight(Math.max(tree.getRowHeight(), 24));
        tree.addTreeSelectionListener(e -> {
            if (!filling) {
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) tree.getLastSelectedPathComponent();
                selected = node == null ? null : (AppletDraft.Part) node.getUserObject();
                showPart();
            }
        });
        addGroup.addActionListener(e -> {
            AppletDraft.Group group = draft.addGroup(newGroupTitle());
            edited(group);
        });
        add.addActionListener(e -> addPlugin());
        again.addActionListener(e -> {
            if (selected instanceof AppletDraft.Item item) {
                edited(draft.addAgain(item, MetaCreatorText.againTitle(draft, item, plugins.list())));
            }
        });
        again.setToolTipText("The same plugin again, with its own settings");
        remove.addActionListener(e -> removeSelected());
        up.addActionListener(e -> move(-1));
        down.addActionListener(e -> move(1));

        JPanel adding = new JPanel(new BorderLayout(6, 0));
        adding.add(toAdd, BorderLayout.CENTER);
        adding.add(add, BorderLayout.EAST);
        JPanel buttons = new JPanel(new GridBagLayout());
        List<List<JButton>> rows = List.of(List.of(addGroup, again), List.of(up, down, remove));
        for (int row = 0; row < rows.size(); row++) {
            JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
            rows.get(row).forEach(line::add);
            GridBagConstraints at = new GridBagConstraints();
            at.gridy = row;
            at.weightx = 1;
            at.fill = GridBagConstraints.HORIZONTAL;
            buttons.add(line, at);
        }
        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.add(adding, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.CENTER);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JLabel heading = new JLabel("The Outlook bar");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(new JScrollPane(tree), BorderLayout.CENTER);
        panel.add(south, BorderLayout.SOUTH);
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        return panel;
    }

    /** Puts the plugin chosen below the bar at the end of the chosen group, or of the last group. */
    private void addPlugin() {
        List<PluginInfo> installed = plugins.list();
        int chosen = toAdd.getSelectedIndex();
        if (chosen < 0 || chosen >= installed.size()) {
            return;
        }
        AppletDraft.Group group = switch (selected) {
            case AppletDraft.Group g -> g;
            case AppletDraft.Item item -> draft.groupOf(item);
            case null -> draft.groups().isEmpty() ? draft.addGroup("Plugins") : draft.groups().get(draft.groups().size() - 1);
        };
        edited(group.add(installed.get(chosen).id()));
    }

    private void removeSelected() {
        switch (selected) {
            case AppletDraft.Group group -> {
                if (!group.items().isEmpty() && JOptionPane.showConfirmDialog(this, "Remove the group \"" + group.title()
                        + "\" and everything in it?", MetaCreatorText.TITLE, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                    return;
                }
                draft.remove(group);
            }
            case AppletDraft.Item item -> draft.remove(item);
            case null -> {
                return;
            }
        }
        edited(null);
    }

    private void move(int by) {
        switch (selected) {
            case AppletDraft.Group group -> draft.move(group, by);
            case AppletDraft.Item item -> draft.move(item, by);
            case null -> {
                return;
            }
        }
        edited(selected);
    }

    private String newGroupTitle() {
        List<String> taken = draft.groups().stream().map(AppletDraft.Group::title).toList();
        String title = "Group " + (draft.groups().size() + 1);
        for (int n = draft.groups().size() + 2; taken.contains(title); n++) {
            title = "Group " + n;
        }
        return title;
    }

    /** Builds the tree again after the bar changed shape, choosing {@code part}. */
    private void showBar(AppletDraft.Part part) {
        filling = true;
        try {
            DefaultMutableTreeNode root = new DefaultMutableTreeNode();
            DefaultMutableTreeNode chosen = null;
            for (AppletDraft.Group group : draft.groups()) {
                DefaultMutableTreeNode node = new DefaultMutableTreeNode(group);
                chosen = group == part ? node : chosen;
                for (AppletDraft.Item item : group.items()) {
                    DefaultMutableTreeNode leaf = new DefaultMutableTreeNode(item, false);
                    chosen = item == part ? leaf : chosen;
                    node.add(leaf);
                }
                root.add(node);
            }
            bar.setRoot(root);
            for (int row = 0; row < tree.getRowCount(); row++) {
                tree.expandRow(row);
            }
            if (chosen != null) {
                TreePath path = new TreePath(chosen.getPath());
                tree.setSelectionPath(path);
                tree.scrollPathToVisible(path);
            }
            selected = chosen == null ? null : part;
        } finally {
            filling = false;
        }
        showPart();
    }

    private void fillPluginChoices() {
        toAdd.removeAllItems();
        plugins.list().forEach(plugin -> toAdd.addItem(MetaCreatorText.choice(plugin)));
    }

    // ---- The tabs, on the right

    private JTabbedPane tabs() {
        details.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = 0;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.insets = new Insets(0, 0, 16, 0);
        details.add(appletForm, at);
        details.add(partForm, at);
        GridBagConstraints rest = new GridBagConstraints();
        rest.gridx = 0;
        rest.weighty = 1;
        details.add(Box.createGlue(), rest);
        detailsScroller.setBorder(BorderFactory.createEmptyBorder());
        tabs.addTab("Details", detailsScroller);

        problemList.setCellRenderer(new ProblemRenderer());
        problemList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    goTo(problemList.getSelectedValue());
                }
            }
        });
        JPanel problemsPanel = new JPanel(new BorderLayout(0, 8));
        problemsPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        problemsPanel.add(summary, BorderLayout.NORTH);
        problemsPanel.add(new JScrollPane(problemList), BorderLayout.CENTER);
        problemsPanel.add(new WrappedText("Double-click a problem to go to the part it's about."), BorderLayout.SOUTH);
        tabs.addTab("Problems", problemsPanel);

        preview.setEditable(false);
        preview.setFont(new Font(Font.MONOSPACED, Font.PLAIN, preview.getFont().getSize()));
        tabs.addTab("File", new JScrollPane(preview));

        copy.addActionListener(e -> {
            if (file != null) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(MetaCreatorText.commands(file)), null);
                DToast.info(this, MetaCreatorText.COPIED);
            }
        });
        testRun.setVisible(false);
        testRun.setToolTipText("Starts the saved file in a window of its own");
        testRun.addActionListener(e -> startTestRun());
        JPanel runButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        runButtons.add(copy);
        runButtons.add(Box.createHorizontalStrut(8));
        runButtons.add(testRun);
        JPanel run = new JPanel(new BorderLayout(0, 10));
        run.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        commands.setFont(new Font(Font.MONOSPACED, Font.PLAIN, commands.getFont().getSize()));
        run.add(commands, BorderLayout.NORTH);
        run.add(runButtons, BorderLayout.CENTER);
        JPanel runTop = new JPanel(new BorderLayout());
        runTop.add(run, BorderLayout.NORTH);
        tabs.addTab("Run it", runTop);
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == PROBLEMS) {
                check();
            }
        });
        return tabs;
    }

    /** The applet's own settings: name, id, themes, breadcrumbs and icons. */
    private void showAppletForm() {
        appletForm.removeAll();
        int row = 0;
        place(appletForm, heading("The applet"), 0, row++, 3);

        DTextField name = text(draft.name(), 22, draft::setName);
        name.setValidator(text -> text.isBlank() ? Optional.of("It needs a name.") : Optional.empty());
        row = field(appletForm, row, "Name", name, null);
        row = field(appletForm, row, "Id", text(draft.id(), 22, draft::setId), MetaCreatorText.ID_HINT);

        List<String> themes = new ArrayList<>(List.of(MetaCreatorText.USUAL));
        Arrays.stream(DTheme.values()).map(DTheme::displayName).forEach(themes::add);
        row = field(appletForm, row, "Swing theme", choice(themes, draft.swingTheme(), draft::setSwingTheme), null);
        row = field(appletForm, row, "JavaFX theme", text(draft.fxTheme(), 22, draft::setFxTheme), MetaCreatorText.OTHER_THEME_HINT);

        DToggleSwitch breadcrumbs = new DToggleSwitch("Show the trail above each screen", draft.breadcrumbs());
        breadcrumbs.addActionListener(e -> {
            draft.setBreadcrumbs(breadcrumbs.isSelected());
            edited();
        });
        row = field(appletForm, row, "Breadcrumbs", breadcrumbs, null);

        List<String> sets = new ArrayList<>(List.of(MetaCreatorText.USUAL));
        sets.addAll(MetaCreatorText.ICON_SETS);
        String set = draft.iconSet().map(each -> each.name().toLowerCase(Locale.ROOT)).orElse("");
        field(appletForm, row, "Icons", choice(sets, set, word -> draft.setIconSet(word.isEmpty() ? null
                : IconSet.valueOf(word.toUpperCase(Locale.ROOT)))), null);
    }

    /** The chosen group or item, and the item's settings. */
    private void showPart() {
        partForm.removeAll();
        int row = 0;
        switch (selected) {
            case AppletDraft.Group group -> {
                place(partForm, heading("Group"), 0, row++, 3);
                field(partForm, row, "Title", text(group.title(), 22, title -> {
                    group.setTitle(title);
                    bar.nodeChanged(selectedNode());
                }), null);
            }
            case AppletDraft.Item item -> itemForm(item);
            case null -> place(partForm, new WrappedText(MetaCreatorText.NOTHING_SELECTED), 0, row, 3);
        }
        boolean item = selected instanceof AppletDraft.Item;
        again.setEnabled(item);
        remove.setEnabled(selected != null);
        up.setEnabled(selected != null);
        down.setEnabled(selected != null);
        partForm.revalidate();
        partForm.repaint();
        details.revalidate();
        details.repaint();
        if (selected != shown) {
            // Something else was chosen: show its form from the top, below the applet's own settings.
            shown = selected;
            SwingUtilities.invokeLater(() -> {
                int top = selected == null ? 0 : Math.max(0, partForm.getY() - 4);
                int most = Math.max(0, details.getHeight() - detailsScroller.getViewport().getHeight());
                detailsScroller.getViewport().setViewPosition(new Point(0, Math.min(top, most)));
            });
        }
    }

    private void itemForm(AppletDraft.Item item) {
        int row = 0;
        place(partForm, heading("Plugin on the bar"), 0, row++, 3);
        List<PluginInfo> installed = plugins.list();
        Optional<PluginInfo> plugin = installed.stream().filter(each -> each.id().equals(item.plugin())).findFirst();

        List<String> names = new ArrayList<>(installed.stream().map(MetaCreatorText::choice).toList());
        if (plugin.isEmpty()) {
            names.add(item.plugin() + " (not installed)");
        }
        JComboBox<String> which = new JComboBox<>(names.toArray(String[]::new));
        which.setSelectedIndex(plugin.map(installed::indexOf).orElse(installed.size()));
        which.addActionListener(e -> {
            if (which.getSelectedIndex() < installed.size()) {
                item.setPlugin(installed.get(which.getSelectedIndex()).id());
                edited(item);   // its settings are another plugin's now
            }
        });
        row = field(partForm, row, "Plugin", which, null);
        DTextField with = text(item.with(), 22, name -> {
            item.setWith(name);
            bar.nodeChanged(selectedNode());
        });
        row = field(partForm, row, "On the bar", text(item.title(), 22, title -> {
            String before = item.with();
            draft.retitle(item, title);
            if (!item.with().equals(before)) {
                SwingUtilities.invokeLater(() -> with.setText(item.with()));   // not while this field is being changed
            }
            bar.nodeChanged(selectedNode());
        }), MetaCreatorText.TITLE_HINT);

        List<String> colours = Arrays.stream(IconColour.values()).map(IconColour::displayName).toList();
        JComboBox<String> colour = new JComboBox<>(colours.toArray(String[]::new));
        colour.setSelectedIndex(item.colour().ordinal());
        colour.addActionListener(e -> {
            item.setColour(IconColour.values()[colour.getSelectedIndex()]);
            bar.nodeChanged(selectedNode());
            edited();
        });
        row = field(partForm, row, "Icon colour", colour, null);
        row = field(partForm, row, "Settings name", with, MetaCreatorText.WITH_HINT);

        List<AppletDraft.Group> groups = draft.groups();
        JComboBox<String> group = new JComboBox<>(groups.stream().map(AppletDraft.Group::title).toArray(String[]::new));
        group.setSelectedIndex(groups.indexOf(draft.groupOf(item)));
        group.addActionListener(e -> {
            AppletDraft.Group to = groups.get(group.getSelectedIndex());
            if (to != draft.groupOf(item)) {
                draft.moveTo(item, to);
                edited(item);
            }
        });
        row = field(partForm, row, "In the group", group, null);

        place(partForm, heading("Its settings"), 0, row++, 3);
        if (plugin.isEmpty()) {
            place(partForm, new WrappedText(MetaCreatorText.NOT_INSTALLED), 0, row++, 3);
        } else if (plugin.get().settings().isEmpty()) {
            place(partForm, new WrappedText(MetaCreatorText.NO_SETTINGS), 0, row++, 3);
        } else {
            place(partForm, new WrappedText(MetaCreatorText.NOT_SET + " " + MetaCreatorText.FIXED_HINT), 0, row++, 3);
            for (PluginSetting setting : plugin.get().settings()) {
                row = setting(item, setting, row);
            }
        }
        List<String> others = item.values().keySet().stream()
                .filter(name -> plugin.map(p -> p.settings().stream().noneMatch(s -> s.name().equals(name))).orElse(true)).toList();
        for (String other : others) {
            place(partForm, new WrappedText("Also in the file: " + other + " = " + MetaCreatorText.typed(item.values().get(other))),
                    0, row++, 3);
        }
    }

    /** A row for one of the plugin's settings: its value, whether it's fixed, and what it is. */
    private int setting(AppletDraft.Item item, PluginSetting setting, int row) {
        JCheckBox fixed = new JCheckBox("Fixed");
        fixed.setName(setting.name() + " fixed");
        fixed.setSelected(item.fixed().contains(setting.name()));
        fixed.setEnabled(item.values().containsKey(setting.name()));
        fixed.addActionListener(e -> {
            item.setFixed(setting.name(), fixed.isSelected());
            edited();
        });
        Consumer<Object> set = value -> {
            item.set(setting.name(), value);
            fixed.setEnabled(value != null);
            fixed.setSelected(item.fixed().contains(setting.name()));
        };
        JComponent field;
        if (setting.kind() instanceof PluginSetting.Choice choice) {
            List<String> words = new ArrayList<>(List.of(""));
            words.addAll(choice.options().keySet());
            List<String> shown = new ArrayList<>(List.of(MetaCreatorText.USUAL));
            shown.addAll(choice.options().values());
            JComboBox<String> box = new JComboBox<>(shown.toArray(String[]::new));
            Object now = item.values().get(setting.name());
            box.setSelectedIndex(Math.max(0, words.indexOf(now)));
            box.addActionListener(e -> {
                set.accept(box.getSelectedIndex() == 0 ? null : words.get(box.getSelectedIndex()));
                edited();
            });
            field = box;
        } else {
            DTextField text = text(MetaCreatorText.typed(item.values().get(setting.name())),
                    setting.kind() instanceof PluginSetting.Whole ? 8 : 22,
                    typed -> set.accept(MetaCreatorText.value(setting, typed)));
            text.setValidator(typed -> typed.isBlank() ? Optional.empty() : setting.typedProblem(typed.strip()));
            field = text;
        }
        field.setName(setting.name());
        JLabel label = new JLabel(setting.label());
        label.setLabelFor(field);
        place(partForm, label, 0, row, 1);
        place(partForm, field, 1, row, 1);
        place(partForm, fixed, 2, row++, 1);
        place(partForm, new WrappedText(MetaCreatorText.about(setting)), 1, row++, 2);
        return row;
    }

    // ---- Opening, checking and saving

    /** Shows {@code applet}, which came from {@code from} ({@code null} if it's new). */
    private void show(AppletDraft applet, Path from) {
        draft = applet;
        file = from;
        changed = false;
        problems = List.of();
        fillPluginChoices();
        filling = true;
        try {
            showAppletForm();
        } finally {
            filling = false;
        }
        showBar(draft.groups().isEmpty() ? null : draft.groups().get(0));
        showProblems();
        refresh();
        tabs.setSelectedIndex(DETAILS);
        SwingUtilities.invokeLater(() -> detailsScroller.getViewport().setViewPosition(new Point(0, 0)));
    }

    private void startNew() {
        if (leaveChanges()) {
            show(AppletDraft.create("My applet"), null);
        }
    }

    private void chooseAndOpen() {
        if (!leaveChanges()) {
            return;
        }
        JFileChooser chooser = chooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            open(chooser.getSelectedFile().toPath());
        }
    }

    /**
     * Opens an applet file to change.
     *
     * @return whether it could be read; if not, someone has been told why
     */
    boolean open(Path from) {
        try {
            show(AppletDraft.of(AppletReader.read(from)), from);
            if (Json.hasComments(Files.readString(from, StandardCharsets.UTF_8))) {
                DToast.warning(this, MetaCreatorText.COMMENTS);
            }
            return true;
        } catch (AppletException | IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "This applet can't be opened", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /** Checks the applet, and shows what's wrong on the Problems tab. */
    List<AppletCheck.Problem> check() {
        problems = AppletCheck.check(draft, plugins.plugins());
        showProblems();
        return problems;
    }

    private void save() {
        if (file == null) {
            saveAs();
            return;
        }
        Optional<Path> to = whereTo(file);
        to.ifPresent(this::saveTo);
    }

    private void saveAs() {
        JFileChooser chooser = chooser();
        String name = draft.id().isEmpty() ? draft.name() : draft.id();
        chooser.setSelectedFile(chooser.getCurrentDirectory().toPath().resolve(
                (name.isBlank() ? "applet" : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")) + ".json").toFile());
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path chosen = chooser.getSelectedFile().toPath();
        if (!chosen.getFileName().toString().endsWith(".json")) {
            chosen = chosen.resolveSibling(chosen.getFileName() + ".json");
        }
        if (Files.exists(chosen) && !chosen.equals(file) && !hasComments(chosen)
                && JOptionPane.showConfirmDialog(this, "There's already a file called " + chosen.getFileName() + ". Save over it?",
                        MetaCreatorText.TITLE, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        whereTo(chosen).ifPresent(this::saveTo);
    }

    /** {@code chosen}, or a copy beside it if it has comments and someone would rather keep them, or empty to stop. */
    private Optional<Path> whereTo(Path chosen) {
        if (!hasComments(chosen)) {
            return Optional.of(chosen);
        }
        Object[] options = {MetaCreatorText.SAVE_COPY, MetaCreatorText.SAVE_OVER, "Cancel"};
        int answer = JOptionPane.showOptionDialog(this, MetaCreatorText.COMMENTS + "\n\nA copy would be called "
                + MetaCreatorText.copyBeside(chosen).getFileName() + ".", MetaCreatorText.TITLE, JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        return switch (answer) {
            case 0 -> Optional.of(MetaCreatorText.copyBeside(chosen));
            case 1 -> Optional.of(chosen);
            default -> Optional.empty();
        };
    }

    private static boolean hasComments(Path file) {
        try {
            return Files.isRegularFile(file) && Json.hasComments(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException unreadable) {
            return false;
        }
    }

    /**
     * Checks the applet, and saves it to {@code to} if nothing is wrong. Asks nothing: the buttons ask first.
     *
     * @return whether it was saved
     */
    boolean saveTo(Path to) {
        if (AppletCheck.hasErrors(check())) {
            tabs.setSelectedIndex(PROBLEMS);
            DToast.warning(this, MetaCreatorText.NOT_SAVED);
            return false;
        }
        try {
            AppletWriter.save(draft, to);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "It couldn't be saved", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        file = to;
        changed = false;
        refresh();
        tabs.setSelectedIndex(RUN);
        DToast.success(this, "Saved to " + to.getFileName() + ".");
        return true;
    }

    /** Whether it's all right to leave what's on screen: nothing unsaved, or someone says so. */
    private boolean leaveChanges() {
        return !changed || JOptionPane.showConfirmDialog(this, MetaCreatorText.DISCARD, MetaCreatorText.TITLE,
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
    }

    private JFileChooser chooser() {
        JFileChooser chooser = new JFileChooser((file == null ? MetaCreatorText.startingFolder() : file.getParent()).toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("Applet files (.json)", "json"));
        return chooser;
    }

    private void startTestRun() {
        if (file == null || testRunMain == null) {
            return;
        }
        try {
            TestRun.start(file, testRunMain);
            DToast.info(this, MetaCreatorText.TEST_RUN_STARTED);
        } catch (IOException e) {
            DToast.error(this, "It couldn't be started: " + e.getMessage());
        }
    }

    // ---- Keeping the screen up to date

    /** Something changed the bar's shape: show it again, choosing {@code part}. */
    private void edited(AppletDraft.Part part) {
        showBar(part);
        edited();
    }

    /** Something changed: the file, the status and the problems are out of date. */
    private void edited() {
        if (filling) {
            return;
        }
        changed = true;
        refresh();
    }

    private void refresh() {
        preview.setText(AppletWriter.write(draft));
        preview.setCaretPosition(0);
        status.setText(MetaCreatorText.status(Optional.ofNullable(file), changed));
        showCommands();
        applyIcons();
    }

    private void showCommands() {
        commands.setText(file == null ? MetaCreatorText.NOT_SAVED_YET : MetaCreatorText.commands(file)
                + (changed ? "\n\nThese run the file as it was last saved." : ""));
        copy.setEnabled(file != null);
        testRun.setEnabled(file != null);
    }

    private void showProblems() {
        problemRows.clear();
        problems.forEach(problemRows::addElement);
        summary.setText(MetaCreatorText.summary(problems));
        tabs.setTitleAt(PROBLEMS, problems.isEmpty() ? "Problems" : "Problems (" + problems.size() + ")");
    }

    private void goTo(AppletCheck.Problem problem) {
        if (problem != null) {
            showBar(problem.part().orElse(null));
            tabs.setSelectedIndex(DETAILS);
        }
    }

    private DefaultMutableTreeNode selectedNode() {
        return (DefaultMutableTreeNode) tree.getLastSelectedPathComponent();
    }

    private void applyIcons() {
        newApplet.setIcon(SwingIcons.small("new", 16).orElse(null));
        open.setIcon(SwingIcons.small("open", 16).orElse(null));
        save.setIcon(SwingIcons.small("save", 16).orElse(null));
        add.setIcon(SwingIcons.small("add", 16).orElse(null));
        remove.setIcon(SwingIcons.small("remove", 16).orElse(null));
        copy.setIcon(SwingIcons.small("copy", 16).orElse(null));
        testRun.setIcon(SwingIcons.small("run", 16).orElse(null));
        tree.repaint();
        problemList.repaint();
    }

    // ---- Small pieces

    /** A text field that gives each change to {@code set}, and counts it as a change. */
    private DTextField text(String value, int columns, Consumer<String> set) {
        DTextField field = new DTextField(value, columns);
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // only the style changed
            }

            private void changed() {
                set.accept(field.getText());
                edited();
            }
        });
        return field;
    }

    /** A list of {@code words}, the first meaning "none", that gives the chosen one (or {@code ""}) to {@code set}. */
    private JComboBox<String> choice(List<String> words, String now, Consumer<String> set) {
        List<String> all = new ArrayList<>(words);
        if (!now.isEmpty() && !all.contains(now)) {
            all.add(now);   // a name this toolkit doesn't know, kept as the file has it
        }
        JComboBox<String> box = new JComboBox<>(all.toArray(String[]::new));
        box.setSelectedIndex(now.isEmpty() ? 0 : all.indexOf(now));
        box.addActionListener(e -> {
            set.accept(box.getSelectedIndex() == 0 ? "" : all.get(box.getSelectedIndex()));
            edited();
        });
        return box;
    }

    private static JLabel heading(String text) {
        JLabel heading = new JLabel(text);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() * 1.1f));
        return heading;
    }

    /** A labelled control, with a line about it underneath if {@code hint} isn't {@code null}. */
    private static int field(JPanel form, int row, String label, JComponent control, String hint) {
        JLabel words = new JLabel(label);
        words.setLabelFor(control);
        control.setName(label);
        place(form, words, 0, row, 1);
        place(form, control, 1, row++, 2);
        if (hint != null) {
            place(form, new WrappedText(hint), 1, row++, 2);
        }
        return row;
    }

    private static void place(JPanel form, JComponent part, int column, int row, int width) {
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = column;
        at.gridy = row;
        at.gridwidth = width;
        at.anchor = GridBagConstraints.LINE_START;
        boolean words = part instanceof WrappedText;
        at.weightx = column == 1 ? 1 : 0;
        at.fill = words ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        at.insets = new Insets(words ? 2 : 8, 0, 0, 12);
        form.add(part, at);
    }

    private Icon icon(AppletDraft.Item item) {
        Optional<PluginInfo> plugin = plugins.list().stream().filter(each -> each.id().equals(item.plugin())).findFirst();
        if (plugin.isEmpty()) {
            return SwingIcons.small("warning", 16).orElse(null);
        }
        return Optional.ofNullable(plugin.get().iconId()).flatMap(id -> SwingIcons.small(id, 16, item.colour()))
                .or(() -> SwingIcons.small("plugins", 16)).orElse(null);
    }

    // ---- For tests

    AppletDraft draft() {
        return draft;
    }

    JTree tree() {
        return tree;
    }

    /** The control for a field or setting on the Details tab, by its label or the setting's name. */
    JComponent field(String name) {
        for (JPanel form : List.of(appletForm, partForm)) {
            for (Component part : form.getComponents()) {
                if (name.equals(part.getName())) {
                    return (JComponent) part;
                }
            }
        }
        throw new IllegalArgumentException("No field called " + name);
    }

    /** Chooses a group or item, as clicking it on the bar would. */
    void select(AppletDraft.Part part) {
        showBar(part);
    }

    String preview() {
        return preview.getText();
    }

    String commands() {
        return commands.getText();
    }

    JTabbedPane tabsForTest() {
        return tabs;
    }

    Map<String, JButton> buttons() {
        return Map.of("Add group", addGroup, "Add", add, "Add again", again, "Remove", remove, "Up", up, "Down", down);
    }

    JComboBox<String> toAdd() {
        return toAdd;
    }

    // ---- Renderers and the scrolling panel

    /** A group in bold; an item with its plugin's icon in its colour, and its settings name if it has one. */
    private final class PartRenderer extends DefaultTreeCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTreeCellRendererComponent(JTree in, Object value, boolean chosen, boolean expanded, boolean leaf,
                int row, boolean focused) {
            super.getTreeCellRendererComponent(in, value, chosen, expanded, leaf, row, focused);
            Object part = ((DefaultMutableTreeNode) value).getUserObject();
            if (part instanceof AppletDraft.Group group) {
                setText(group.title().isBlank() ? "(no title)" : group.title());
                setFont(in.getFont().deriveFont(Font.BOLD));
                setIcon(SwingIcons.small("folder", 16).orElse(getIcon()));
            } else if (part instanceof AppletDraft.Item item) {
                String label = MetaCreatorText.label(item, plugins.list());
                setText(item.with().isEmpty() ? label : label + "  ·  " + item.with());
                setFont(in.getFont());
                setIcon(icon(item));
            }
            return this;
        }
    }

    private static final class ProblemRenderer extends DefaultListCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean chosen, boolean focused) {
            super.getListCellRendererComponent(list, value, index, chosen, focused);
            AppletCheck.Problem problem = (AppletCheck.Problem) value;
            setText(problem.where() + ": " + problem.message());
            setToolTipText(MetaCreatorText.line(problem));
            setIcon(SwingIcons.small(problem.error() ? "error" : "warning", 16).orElse(null));
            return this;
        }
    }

    /** As wide as the space there is, so its words wrap, and scrolling only down. */
    private static final class Details extends JPanel implements Scrollable {

        @Serial
        private static final long serialVersionUID = 1L;

        Details() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
