package com.dframework.office.swing;

import static com.dframework.office.swing.Bars.below;
import static com.dframework.office.swing.Bars.compact;
import static com.dframework.office.swing.Bars.gap;
import static com.dframework.office.swing.Bars.item;

import com.dframework.kb.swing.HelpWindow;
import com.dframework.office.Help;
import com.dframework.office.Recovering;
import com.dframework.office.numeri.BookCommands;
import com.dframework.office.numeri.BookCommands.Command;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookDesk.Tab;
import com.dframework.office.numeri.BookEditor;
import com.dframework.office.numeri.BookPages;
import com.dframework.office.numeri.CellFormat;
import com.dframework.office.numeri.Seek;
import com.dframework.office.numeri.Sheet;
import com.dframework.office.numeri.Workbook;
import com.dframework.office.recovery.Found;
import com.dframework.swing.menu.DContextMenu;
import com.dframework.swing.util.SwingIcons;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** DNumeri's screen: the workbooks in tabs, the bars, the formula, the cells, and the sheets along the bottom. */
final class NumeriView extends JPanel implements BookCommands.Screen {

    private static final long serialVersionUID = 1L;

    private final transient BookDesk desk;
    private final transient BookCommands commands;
    private final transient Supplier<Clipboard> clipboard;
    final JTextField place = new JTextField(8);
    final JTextField formula = new JTextField();
    final GridView grid;
    final JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
    final JPanel sheets = new Bars.Wrapping();
    final JComboBox<String> shape = new JComboBox<>();
    final transient Map<Command, AbstractButton> buttons = new HashMap<>();
    final JPanel finding = new Bars.Wrapping();
    final JTextField findWords = new JTextField(13);
    final JTextField replaceWith = new JTextField(13);
    final JCheckBox matchCase = new JCheckBox("Match case");
    final JCheckBox whole = new JCheckBox("Whole cell");
    final JLabel status = new JLabel(" ");
    final JLabel note = new JLabel(" ");
    /** What has no recovery copy, if anything. */
    final JLabel sign = new JLabel("");
    private final JButton percent = new JButton("100%");
    private final transient Set<BookEditor> watched = new HashSet<>();
    private transient List<String> sheetsShown = List.of();
    /** Whether the bars are being set to what's in the cell, rather than by a person. */
    private boolean refreshing;

    NumeriView(BookDesk desk, SwingAsks asks) {
        this(desk, asks, () -> Toolkit.getDefaultToolkit().getSystemClipboard());
    }

    /** @param asks shows its notes here, or null if something else answers */
    NumeriView(BookDesk desk, SwingAsks asks, Supplier<Clipboard> clipboard) {
        super(new BorderLayout());
        this.desk = desk;
        this.clipboard = clipboard;
        this.commands = new BookCommands(desk, this);
        this.grid = new GridView(desk, formula);
        if (asks != null) {
            asks.showNotes(this::say);
        }
        JPanel above = new JPanel();
        above.setLayout(new BoxLayout(above, BoxLayout.Y_AXIS));
        for (JComponent each : List.of(actionBar(), formatBar(), findBar(), tabs, formulaBar())) {
            each.setAlignmentX(LEFT_ALIGNMENT);
            above.add(each);
        }
        add(above, BorderLayout.NORTH);
        add(grid, BorderLayout.CENTER);
        JPanel under = new JPanel(new BorderLayout());
        under.add(sheets, BorderLayout.CENTER);
        under.add(statusBar(), BorderLayout.SOUTH);
        add(under, BorderLayout.SOUTH);
        bindKeys();
        DContextMenu.addItems(grid.cells, (target, point) -> menuItems());
        grid.addMouseWheelListener(e -> zoom(e.getWheelRotation() < 0 ? 1 : -1));
        grid.cells.setTransferHandler(new PageTransfer(() -> null, clipped -> {
            if (clipped.files() != null && grid.finish()) {
                clipped.files().forEach(desk::open);
            }
        }, true));
        tabs.setFocusable(false);
        tabs.addChangeListener(e -> {
            if (!refreshing && tabs.getSelectedIndex() >= 0) {
                Tab chosen = desk.tabs().get(tabs.getSelectedIndex());
                if (grid.finish()) {
                    desk.show(chosen);
                    grid.cells.requestFocusInWindow();
                } else {
                    deskChanged();   // what's typed has to be put right first
                }
            }
        });
        desk.onChange(this::deskChanged);
        if (desk.recovery() != null) {
            desk.recovery().onChange(() -> SwingUtilities.invokeLater(this::showSign));
        }
        deskChanged();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(grid.cells::requestFocusInWindow);
    }

    BookDesk desk() {
        return desk;
    }

    BookCommands commands() {
        return commands;
    }

    private BookEditor editor() {
        return desk.shown().editor();
    }

    /** What's being typed is put in its cell first, so that it's saved, printed or counted too. */
    void run(Command command) {
        if (grid.finish()) {
            command.run().run();
        }
    }

    /** Opens a recovery copy, once what's being typed is in its cell. */
    boolean recover(Found found) {
        return grid.finish() && desk.recover(found);
    }

    /** Whether the program can close. */
    boolean mayLeave() {
        return grid.finish() && desk.mayLeave();
    }

    // ---- laying it out ----------------------------------------------------------------------

    private JComponent actionBar() {
        JPanel bar = new Bars.Wrapping();
        for (Command each : List.of(commands.startNew, commands.open, commands.save, commands.print, commands.savePdf)) {
            bar.add(button(each));
        }
        bar.add(gap());
        bar.add(button(commands.undo));
        bar.add(button(commands.redo));
        bar.add(gap());
        for (Command each : List.of(commands.find, commands.sort, commands.freeze)) {
            JButton button = button(each);
            button.setText(each == commands.find ? "Find" : each.words().replace("\u2026", ""));
            bar.add(button);
        }
        JButton cells = compact(new JButton("Rows and Columns \u25be"));
        cells.setToolTipText("Insert, delete, fill and fit rows and columns");
        cells.addActionListener(e -> below(cells, commands.cells.stream().map(this::menuItem).toList()));
        bar.add(cells);
        bar.add(gap());
        JButton out = compact(new JButton("\u2212"));
        JButton in = compact(new JButton("+"));
        out.setToolTipText(commands.zoomOut.tip());
        in.setToolTipText(commands.zoomIn.tip());
        out.addActionListener(e -> zoom(-1));
        in.addActionListener(e -> zoom(1));
        compact(percent).setToolTipText("Choose how large it's shown");
        percent.addActionListener(e -> below(percent, BookCommands.ZOOMS.stream().map(each -> item(each + "%", () -> zoomTo(each))).toList()));
        bar.add(out);
        bar.add(percent);
        bar.add(in);
        bar.add(gap());
        JButton help = compact(new JButton("Help"));
        help.setToolTipText(Help.HINT);
        help.addActionListener(e -> HelpWindow.open(SwingUtilities.getWindowAncestor(this), Help.DECK));
        bar.add(help);
        return bar;
    }

    private JButton button(Command command) {
        JButton button = compact(new JButton());
        if (command.icon() != null) {
            Runnable set = () -> button.setIcon(SwingIcons.small(command.icon(), 16).orElse(null));
            set.run();
            SwingIcons.onChange(set);
        }
        if (button.getIcon() == null) {
            button.setText(command.words());
        }
        named(button, command);
        return button;
    }

    private void named(AbstractButton button, Command command) {
        button.setToolTipText(command.tip());
        button.getAccessibleContext().setAccessibleName(command.words());
        button.addActionListener(e -> {
            run(command);
            refresh();   // a button that stays down only does so if the cell is that way
            if (command != commands.find && !grid.typing()) {
                grid.cells.requestFocusInWindow();
            }
        });
        buttons.put(command, button);
    }

    private JComponent formatBar() {
        JPanel bar = new Bars.Wrapping();
        BookCommands.SHAPES.forEach(each -> shape.addItem(each.words()));
        shape.setToolTipText("How numbers are shown");
        shape.getAccessibleContext().setAccessibleName("How numbers are shown");
        shape.setMaximumRowCount(24);
        shape.setPrototypeDisplayValue("Mmmm");
        shape.setPreferredSize(new Dimension(190, shape.getPreferredSize().height));
        shape.addActionListener(e -> {
            if (!refreshing && shape.getSelectedIndex() >= 0 && grid.finish()) {
                editor().format(look -> look.with(BookCommands.SHAPES.get(shape.getSelectedIndex()).format()));
                grid.cells.requestFocusInWindow();
            }
        });
        bar.add(shape);
        commands.decimals.forEach(each -> bar.add(toggle(each)));
        bar.add(gap());
        commands.effects.forEach(each -> bar.add(toggle(each)));
        bar.add(Bars.colours(BookCommands.COLOUR, "Text colour", "Black", BookCommands.COLOURS, colour -> look(look -> look.withColour(colour))));
        bar.add(Bars.colours(BookCommands.FILL, "Fill colour", "None", BookCommands.FILLS, colour -> look(look -> look.withFill(colour))));
        JButton lines = compact(new JButton(new GlyphIcon(BookCommands.BORDERS)));
        lines.setMargin(new Insets(1, 2, 1, 2));
        lines.setToolTipText("Lines round the cells");
        lines.getAccessibleContext().setAccessibleName("Lines round the cells");
        lines.addActionListener(e -> below(lines, commands.borders.stream().map(this::menuItem).toList()));
        bar.add(lines);
        bar.add(gap());
        commands.aligns.forEach(each -> bar.add(toggle(each)));
        return bar;
    }

    private void look(UnaryOperator<CellFormat> how) {
        if (grid.finish()) {
            editor().format(how);
            grid.cells.requestFocusInWindow();
        }
    }

    private AbstractButton toggle(Command command) {
        AbstractButton button = compact(command.on() == null ? new JButton() : new JToggleButton());
        button.setIcon(new GlyphIcon(command.glyph()));
        button.setMargin(new Insets(1, 2, 1, 2));
        named(button, command);
        return button;
    }

    private JComponent formulaBar() {
        place.setToolTipText("The cell that's selected. Type another, such as B7 or B7:C9, and press Enter to go there");
        place.getAccessibleContext().setAccessibleName("Selected cell");
        place.setName("place");
        place.addActionListener(e -> {
            String to = place.getText();
            if (editor().goTo(to)) {
                grid.reveal();
                grid.cells.requestFocusInWindow();
            } else {
                say("There's no cell called \u201c" + to.strip() + "\u201d.");
                refresh();
            }
        });
        place.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                if (grid.typing()) {
                    grid.finish();
                    place.requestFocusInWindow();
                }
                place.selectAll();
            }
        });
        formula.setName("formula");
        formula.setToolTipText("What's in the cell. A formula starts with =");
        formula.getAccessibleContext().setAccessibleName("Formula");
        JPanel bar = new JPanel(new BorderLayout(4, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 4));
        bar.add(place, BorderLayout.WEST);
        bar.add(formula, BorderLayout.CENTER);
        return bar;
    }

    private JMenuItem menuItem(Command command) {
        JMenuItem item = item(command.words(), () -> {
            run(command);
            if (!grid.typing()) {
                grid.cells.requestFocusInWindow();
            }
        });
        if (!command.keys().isEmpty()) {
            item.setAccelerator(Keys.of(command.keys()));
        }
        item.setToolTipText(command.hint().isEmpty() ? null : command.hint());
        return item;
    }

    List<JMenuItem> menuItems() {
        return commands.menu().stream().map(this::menuItem).toList();
    }

    private JComponent statusBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        status.setName("status");
        note.setName("note");
        note.setHorizontalAlignment(JLabel.TRAILING);
        bar.add(status, BorderLayout.WEST);
        bar.add(note, BorderLayout.CENTER);
        sign.setName("sign");
        bar.add(sign, BorderLayout.EAST);
        return bar;
    }

    private void bindKeys() {
        for (Command each : commands.all()) {
            if (each.keys().isEmpty()) {
                continue;
            }
            KeyStroke keys = Keys.of(each.keys());
            Runnable run = () -> {
                // Another sheet can be looked at in the middle of a formula, to point at its cells.
                if (grid.canPointElsewhere() && each.keys().contains("PAGE_")) {
                    each.run().run();
                } else {
                    run(each);
                }
            };
            if (each.inGrid()) {
                Keys.bind(grid.cells, WHEN_FOCUSED, keys, () -> {
                    run.run();
                    if (each != commands.find && !each.keys().equals("Shortcut+A")) {
                        grid.reveal();
                    }
                });
            } else {
                Keys.bind(this, WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, keys, run);
            }
        }
    }

    // ---- showing what's there ---------------------------------------------------------------

    private void deskChanged() {
        List<Tab> open = desk.tabs();
        Set<BookEditor> editors = open.stream().map(Tab::editor).collect(Collectors.toSet());
        watched.retainAll(editors);
        for (Tab each : open) {
            if (watched.add(each.editor())) {
                each.editor().onChange(() -> {
                    if (desk.shown() == each) {
                        refresh();
                    }
                });
            }
        }
        refreshing = true;
        while (tabs.getTabCount() > open.size()) {
            tabs.removeTabAt(tabs.getTabCount() - 1);
        }
        for (int i = 0; i < open.size(); i++) {
            if (i == tabs.getTabCount()) {
                JPanel nothing = new JPanel();
                nothing.setPreferredSize(new Dimension(0, 0));   // the cells below are for whichever tab is chosen
                tabs.addTab("", nothing);
                tabs.setTabComponentAt(i, new BookTab());
            }
            ((BookTab) tabs.getTabComponentAt(i)).show(open.get(i));
        }
        tabs.setSelectedIndex(open.indexOf(desk.shown()));
        refreshing = false;
        refresh();
    }

    /** A workbook's name, and what closes it. */
    private final class BookTab extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JLabel name = new JLabel();
        private transient Tab tab;

        BookTab() {
            super(new FlowLayout(FlowLayout.LEADING, 4, 0));
            setOpaque(false);
            JButton close = compact(new JButton("\u00d7"));
            close.setMargin(new Insets(0, 3, 0, 3));
            close.setBorderPainted(false);
            close.setContentAreaFilled(false);
            close.setToolTipText(commands.close.tip());
            close.getAccessibleContext().setAccessibleName("Close");
            close.addActionListener(e -> {
                if (grid.finish()) {
                    desk.close(tab);
                }
            });
            add(name);
            add(close);
        }

        void show(Tab now) {
            tab = now;
            String words = now.title();
            if (!words.equals(name.getText())) {
                name.setText(words);
                int at = tabs.indexOfTabComponent(this);
                if (at >= 0) {
                    tabs.setTitleAt(at, words);   // for screen readers, and the list of tabs that don't fit
                    tabs.setToolTipTextAt(at, now.file() == null ? "Not saved yet" : now.file().toString());
                }
            }
        }
    }

    /** Shows how the cell is on the bars, and what's selected. */
    void refresh() {
        refreshing = true;
        BookEditor editor = editor();
        CellFormat look = editor.look();
        shape.setSelectedIndex(BookCommands.shape(look.number()));
        buttons.forEach((command, button) -> {
            if (command.on() != null) {
                button.setSelected(command.on().test(look));
            }
        });
        buttons.get(commands.undo).setEnabled(editor.book().canUndo());
        buttons.get(commands.redo).setEnabled(editor.book().canRedo());
        int at = tabs.getSelectedIndex();
        if (at >= 0) {
            ((BookTab) tabs.getTabComponentAt(at)).show(desk.shown());
        }
        place.setText(BookCommands.place(editor));
        String words = BookCommands.status(desk.shown());
        status.setText(words);
        status.setToolTipText(words);
        showSheets();
        grid.refresh();
        refreshing = false;
    }

    private void showSheets() {
        List<String> names = editor().book().book().sheets().stream().map(Sheet::name).toList();
        if (!names.equals(sheetsShown)) {
            sheetsShown = names;
            sheets.removeAll();
            for (int i = 0; i < names.size(); i++) {
                int which = i;
                JToggleButton button = compact(new JToggleButton(names.get(i)));
                button.setToolTipText("Double-click to rename it. Right-click for more");
                button.addActionListener(e -> goToSheet(which));
                button.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && grid.finish()) {
                            desk.renameSheet();
                        }
                    }
                });
                DContextMenu.addItems(button, (target, point) -> {
                    goToSheet(which);
                    return commands.sheets.stream().map(this::menuItem).toList();
                });
                sheets.add(button);
            }
            JButton add = compact(new JButton("+"));
            add.setToolTipText(commands.sheets.getFirst().tip());
            add.getAccessibleContext().setAccessibleName(commands.sheets.getFirst().words());
            add.addActionListener(e -> {
                run(commands.sheets.getFirst());
                grid.cells.requestFocusInWindow();
            });
            sheets.add(add);
            sheets.revalidate();
            sheets.repaint();
        }
        for (int i = 0; i < names.size(); i++) {
            ((JToggleButton) sheets.getComponent(i)).setSelected(i == editor().sheet());
        }
    }

    private void goToSheet(int which) {
        if (grid.canPointElsewhere() || grid.finish()) {
            editor().showSheet(which);
            if (!grid.typing()) {
                grid.cells.requestFocusInWindow();
            }
        }
        refresh();
    }

    /** Shows, for as long as it's so, that something open has no recovery copy, and says why once. */
    private void showSign() {
        String now = Recovering.sign(desk.recovery());
        if (!now.equals(sign.getText())) {
            sign.setText(now);
            sign.setToolTipText(now.isEmpty() ? null : Recovering.why(desk.recovery()));
            say(now.isEmpty() ? Recovering.AGAIN : Recovering.why(desk.recovery()));
        }
    }

    private void say(String words) {
        note.setText(words.isEmpty() ? " " : words);
        note.setToolTipText(words.isEmpty() ? null : words);
    }

    // ---- what only a screen can do ----------------------------------------------------------

    private void put(String text) {
        try {
            clipboard.get().setContents(new StringSelection(text), null);
        } catch (IllegalStateException e) {
            editor().letGo();
            say("Another program is using the clipboard. Try again in a moment.");
        }
    }

    @Override
    public void copy() {
        put(editor().copy());
    }

    @Override
    public void cut() {
        put(editor().cut());
    }

    @Override
    public void paste(Workbook.Paste what) {
        String text = null;
        try {
            if (clipboard.get().isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                text = (String) clipboard.get().getData(DataFlavor.stringFlavor);
            }
        } catch (IllegalStateException | IOException | UnsupportedFlavorException e) {
            say("Another program is using the clipboard. Try again in a moment.");
            return;
        }
        desk.paste(text, what);
    }

    @Override
    public void edit() {
        grid.edit();
    }

    @Override
    public void fit() {
        editor().fit(editor().area().left(), editor().area().right());
    }

    @Override
    public void zoom(int step) {
        List<Integer> all = BookCommands.ZOOMS;
        int now = grid.percent();
        zoomTo(step == 0 ? 100 : step > 0 ? all.stream().filter(each -> each > now).findFirst().orElse(all.getLast())
                : all.reversed().stream().filter(each -> each < now).findFirst().orElse(all.getFirst()));
    }

    private void zoomTo(int now) {
        if (grid.finish()) {
            grid.zoom(now);
            percent.setText(now + "%");
        }
    }

    @Override
    public void print() {
        BookPages pages = desk.pages();
        if (pages != null) {
            PagePrinter.print(pages, desk.shown().name(), this::say);
        }
    }

    // ---- finding ----------------------------------------------------------------------------

    private JComponent findBar() {
        findWords.getAccessibleContext().setAccessibleName("Find");
        replaceWith.getAccessibleContext().setAccessibleName("Replace with");
        findWords.addActionListener(e -> findNext(true));
        replaceWith.addActionListener(e -> replace());
        List<JComponent> parts = new ArrayList<>(List.of(new JLabel("Find "), findWords, small("Previous", () -> findNext(false)), small("Next", () -> findNext(true)),
                matchCase, whole, new JLabel("Replace with "), replaceWith, small("Replace", this::replace), small("Replace All", this::replaceAll),
                small("Done", this::endFind)));
        parts.forEach(finding::add);
        finding.setVisible(false);
        Keys.bind(finding, WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyStroke.getKeyStroke("ESCAPE"), this::endFind);
        return finding;
    }

    private static JButton small(String words, Runnable run) {
        JButton button = compact(new JButton(words));
        button.addActionListener(e -> run.run());
        return button;
    }

    @Override
    public void find() {
        finding.setVisible(true);
        revalidate();
        findWords.requestFocusInWindow();
        findWords.selectAll();
    }

    private void endFind() {
        finding.setVisible(false);
        revalidate();
        grid.cells.requestFocusInWindow();
    }

    private Seek seek() {
        return new Seek(findWords.getText(), matchCase.isSelected(), whole.isSelected());
    }

    @Override
    public void findNext(boolean forward) {
        if (findWords.getText().isEmpty()) {
            find();
            return;
        }
        say(editor().find(seek(), forward) ? "" : BookCommands.notFound(findWords.getText()));
        grid.reveal();
    }

    void replace() {
        if (!findWords.getText().isEmpty()) {
            say(editor().replace(seek(), replaceWith.getText()) ? "" : BookCommands.NOT_HERE);
            grid.reveal();
        }
    }

    void replaceAll() {
        if (!findWords.getText().isEmpty()) {
            Workbook.Done done = editor().replaceAll(seek(), replaceWith.getText());
            if (done != null) {
                say(BookCommands.replaced(done));
            }
        }
    }
}
