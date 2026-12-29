package com.dframework.office.swing;

import com.dframework.kb.swing.HelpWindow;
import com.dframework.office.Help;
import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Commands;
import com.dframework.office.verba.Commands.Command;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.Desk.Sheet;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.Finder;
import com.dframework.office.verba.PageStack;
import com.dframework.office.verba.ParaFormat;
import com.dframework.office.verba.Style;
import com.dframework.office.verba.Typefaces;
import com.dframework.swing.menu.DContextMenu;
import com.dframework.swing.util.SwingIcons;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** DVerba's screen: the documents in tabs, one formatting bar, and the page. */
final class VerbaView extends JPanel implements Commands.Screen {

    private static final long serialVersionUID = 1L;

    private final transient Desk desk;
    private final transient SwingAsks asks;
    private final transient Commands commands;
    private final transient Supplier<Clipboard> clipboard;
    final PageView page;
    private final JScrollPane scroll;
    final JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
    final JComboBox<String> style = new JComboBox<>();
    final JComboBox<String> font = new JComboBox<>();
    final JComboBox<String> size = new JComboBox<>();
    final transient Map<Command, AbstractButton> buttons = new HashMap<>();
    final JPanel finding = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 3));
    final JTextField findWords = new JTextField(13);
    final JTextField replaceWith = new JTextField(13);
    final JCheckBox matchCase = new JCheckBox("Match case");
    final JCheckBox wholeWords = new JCheckBox("Whole words");
    final JLabel status = new JLabel(" ");
    final JLabel note = new JLabel(" ");
    private final JButton percent = new JButton("100%");
    private final Timer counting = new Timer(250, e -> count());
    private final transient Map<Sheet, Point> scrolled = new WeakHashMap<>();
    private transient Sheet showing;
    private final transient Set<Editor> watched = new HashSet<>();
    /** Whether the bar is being set to what's at the cursor, rather than by a person. */
    private boolean refreshing;

    VerbaView(Desk desk, SwingAsks asks) {
        this(desk, asks, () -> Toolkit.getDefaultToolkit().getSystemClipboard());
    }

    /** @param asks shows its notes here, or null if something else answers */
    VerbaView(Desk desk, SwingAsks asks, Supplier<Clipboard> clipboard) {
        super(new BorderLayout());
        this.desk = desk;
        this.asks = asks;
        this.clipboard = clipboard;
        this.commands = new Commands(desk, this);
        this.showing = desk.shown();
        this.page = new PageView(showing.editor(), this::dropped);
        this.scroll = new JScrollPane(page);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                page.revalidate();
                percent.setText(page.percent() + "%");
            }
        });
        scroll.addMouseWheelListener(e -> {
            if ((e.getModifiersEx() & Keys.shortcut()) != 0) {
                zoom(e.getWheelRotation() < 0 ? 1 : -1);
                e.consume();
            }
        });
        if (asks != null) {
            asks.showNotes(this::say);
        }
        JPanel top = new JPanel(new GridLayout(0, 1));
        top.add(actionBar());
        top.add(formatBar());
        JPanel above = new JPanel(new BorderLayout());
        above.add(top, BorderLayout.NORTH);
        above.add(findBar(), BorderLayout.CENTER);
        above.add(tabs, BorderLayout.SOUTH);
        add(above, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(statusBar(), BorderLayout.SOUTH);
        bindKeys();
        DContextMenu.addItems(page, (target, point) -> menuItems());
        tabs.setFocusable(false);
        tabs.addChangeListener(e -> {
            if (!refreshing && tabs.getSelectedIndex() >= 0) {
                desk.show(desk.sheets().get(tabs.getSelectedIndex()));
                page.requestFocusInWindow();
            }
        });
        counting.setRepeats(false);
        desk.onChange(this::deskChanged);
        deskChanged();
        Thread.ofVirtual().start(() -> {
            List<String> families = Typefaces.here().families();
            SwingUtilities.invokeLater(() -> fillFonts(families));
        });
    }

    Desk desk() {
        return desk;
    }

    Commands commands() {
        return commands;
    }

    private Editor editor() {
        return desk.shown().editor();
    }

    // ---- laying it out ----------------------------------------------------------------------

    private static JPanel bar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEADING, 1, 2));
        bar.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        return bar;
    }

    private static Component gap() {
        return Box.createHorizontalStrut(8);
    }

    private static <T extends AbstractButton> T compact(T button) {
        button.setFocusable(false);   // so that the page keeps the cursor
        button.setMargin(new Insets(2, 4, 2, 4));
        return button;
    }

    private JComponent actionBar() {
        JPanel bar = bar();
        for (Command each : List.of(commands.startNew, commands.open, commands.save, commands.print, commands.savePdf)) {
            bar.add(button(each));
        }
        bar.add(gap());
        bar.add(button(commands.undo));
        bar.add(button(commands.redo));
        bar.add(gap());
        for (Command each : List.of(commands.picture, commands.link, commands.find)) {
            JButton button = button(each);
            button.setText(each == commands.find ? "Find" : each.words().replace("\u2026", ""));
            bar.add(button);
        }
        bar.add(gap());
        JButton out = compact(new JButton("\u2212"));
        JButton in = compact(new JButton("+"));
        out.setToolTipText(commands.zoomOut.tip());
        in.setToolTipText(commands.zoomIn.tip());
        out.addActionListener(e -> zoom(-1));
        in.addActionListener(e -> zoom(1));
        compact(percent).setToolTipText("Choose how large it's shown");
        percent.addActionListener(e -> below(percent, zoomItems()));
        bar.add(out);
        bar.add(percent);
        bar.add(in);
        bar.add(gap());
        JButton help = compact(new JButton("Help"));
        help.setToolTipText("How to write, format and save a document (F1)");
        help.addActionListener(e -> HelpWindow.open(SwingUtilities.getWindowAncestor(this), Help.DECK));
        bar.add(help);
        return bar;
    }

    private List<JMenuItem> zoomItems() {
        List<JMenuItem> items = new ArrayList<>();
        items.add(item("As large as fits", () -> zoom(0)));
        PageStack.ZOOMS.forEach(each -> items.add(item(each + "%", () -> zoomTo(each))));
        return items;
    }

    private JButton button(Command command) {
        JButton button = compact(new JButton());
        Runnable set = () -> button.setIcon(SwingIcons.small(command.icon(), 16).orElse(null));
        set.run();
        SwingIcons.onChange(set);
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
            command.run().run();
            if (command != commands.find) {   // which is where the typing goes next
                page.requestFocusInWindow();
            }
        });
        buttons.put(command, button);
    }

    private JComponent formatBar() {
        JPanel bar = bar();
        for (Style each : Style.values()) {
            style.addItem(each.label());
        }
        combo(style, "Style", 118, chosen -> editor().style(Style.values()[style.getSelectedIndex()]));
        font.setEditable(true);
        size.setEditable(true);
        Commands.SIZES.forEach(each -> size.addItem(Commands.size(each)));
        combo(font, "Font", 150, chosen -> {
            if (!chosen.isBlank()) {
                editor().look(look -> look.withFont(chosen.strip()));
            }
        });
        combo(size, "Size", 62, chosen -> {
            try {
                double points = Double.parseDouble(chosen.strip().replace(',', '.'));
                editor().look(look -> look.withSize(points));
            } catch (NumberFormatException e) {
                refresh();   // it isn't a size, so the old one comes back
            }
        });
        bar.add(style);
        bar.add(font);
        bar.add(size);
        bar.add(gap());
        commands.effects.forEach(each -> bar.add(toggle(each)));
        bar.add(colours(Commands.COLOUR, "Text colour", "Black", Commands.COLOURS, colour -> editor().look(look -> look.withColour(colour == null ? 0 : colour))));
        bar.add(colours(Commands.HIGHLIGHT, "Highlight", "None", Commands.HIGHLIGHTS, colour -> editor().look(look -> look.withHighlight(colour))));
        bar.add(gap());
        commands.aligns.forEach(each -> bar.add(toggle(each)));
        JButton spacing = compact(new JButton(new GlyphIcon(Commands.SPACING)));
        spacing.setToolTipText("Line spacing");
        spacing.getAccessibleContext().setAccessibleName("Line spacing");
        spacing.addActionListener(e -> below(spacing, Commands.SPACINGS.stream().map(each -> item(String.valueOf(each), () -> commands.spacing(each))).toList()));
        bar.add(spacing);
        bar.add(gap());
        commands.lists.forEach(each -> bar.add(toggle(each)));
        return bar;
    }

    private void combo(JComboBox<String> box, String name, int wide, Consumer<String> chosen) {
        box.setToolTipText(name);
        box.getAccessibleContext().setAccessibleName(name);
        box.setMaximumRowCount(18);
        box.setPrototypeDisplayValue("Mmmm");
        box.setPreferredSize(new Dimension(wide, box.getPreferredSize().height));
        box.addActionListener(e -> {
            if (!refreshing && box.getSelectedItem() != null) {
                chosen.accept(box.getSelectedItem().toString());
                page.requestFocusInWindow();
            }
        });
    }

    private AbstractButton toggle(Command command) {
        AbstractButton button = compact(command.on() == null ? new JButton() : new JToggleButton());
        button.setIcon(new GlyphIcon(command.glyph()));
        button.setMargin(new Insets(1, 2, 1, 2));
        named(button, command);
        return button;
    }

    /** A square of a colour. */
    private record Swatch(Color colour) implements Icon {

        @Override
        public void paintIcon(Component on, Graphics g, int x, int y) {
            g.setColor(colour);
            g.fillRect(x, y, 18, 18);
            g.setColor(Color.GRAY);
            g.drawRect(x, y, 17, 17);
        }

        @Override
        public int getIconWidth() {
            return 18;
        }

        @Override
        public int getIconHeight() {
            return 18;
        }
    }

    private JButton colours(String glyph, String name, String none, List<Integer> colours, Consumer<Integer> chosen) {
        JButton button = compact(new JButton(new GlyphIcon(glyph)));
        button.setMargin(new Insets(1, 2, 1, 2));
        button.setToolTipText(name);
        button.getAccessibleContext().setAccessibleName(name);
        button.addActionListener(e -> {
            JPopupMenu menu = new JPopupMenu();
            Consumer<Integer> choose = colour -> {
                menu.setVisible(false);
                chosen.accept(colour);
                page.requestFocusInWindow();
            };
            JPanel grid = new JPanel(new GridLayout(0, 6, 2, 2));
            for (int colour : colours) {
                JButton swatch = compact(new JButton(new Swatch(new Color(colour))));
                swatch.setMargin(new Insets(1, 1, 1, 1));
                swatch.setToolTipText(String.format("#%06X", colour));
                swatch.addActionListener(pressed -> choose.accept(colour));
                grid.add(swatch);
            }
            menu.add(grid);
            menu.add(item(none, () -> choose.accept(null)));
            menu.add(item("Other\u2026", () -> {
                Color other = JColorChooser.showDialog(this, name, Color.BLUE, false);
                if (other != null) {
                    choose.accept(other.getRGB() & 0xFFFFFF);
                }
            }));
            menu.show(button, 0, button.getHeight());
        });
        return button;
    }

    private static JMenuItem item(String words, Runnable run) {
        JMenuItem item = new JMenuItem(words);
        item.addActionListener(e -> run.run());
        return item;
    }

    private static void below(JComponent button, List<JMenuItem> items) {
        JPopupMenu menu = new JPopupMenu();
        items.forEach(menu::add);
        menu.show(button, 0, button.getHeight());
    }

    List<JMenuItem> menuItems() {
        List<JMenuItem> items = new ArrayList<>();
        for (Command each : commands.menu()) {
            JMenuItem item = item(each.words(), each.run());
            item.setEnabled(editor().selected() || each != commands.cut && each != commands.copy);
            if (!each.keys().isEmpty()) {
                item.setAccelerator(Keys.of(each.keys()));
            }
            items.add(item);
        }
        return items;
    }

    private JComponent statusBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        status.setName("status");
        note.setName("note");
        bar.add(status, BorderLayout.WEST);
        bar.add(note, BorderLayout.CENTER);
        note.setHorizontalAlignment(JLabel.TRAILING);
        return bar;
    }

    private void bindKeys() {
        for (Command each : commands.all()) {
            if (!each.keys().isEmpty()) {
                KeyStroke keys = Keys.of(each.keys());
                if (each.inText()) {
                    Keys.bind(page, WHEN_FOCUSED, keys, each.run());
                } else {
                    Keys.bind(this, WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, keys, each.run());
                }
            }
        }
    }

    // ---- showing what's there ---------------------------------------------------------------

    private void fillFonts(List<String> families) {
        refreshing = true;
        Object now = font.getSelectedItem();
        font.removeAllItems();
        families.forEach(font::addItem);
        font.setSelectedItem(now);
        refreshing = false;
    }

    private void deskChanged() {
        List<Sheet> sheets = desk.sheets();
        Sheet now = desk.shown();
        if (now != showing) {
            scrolled.put(showing, scroll.getViewport().getViewPosition());
            showing = now;
            page.show(now.editor());
            Point was = scrolled.getOrDefault(now, new Point());
            SwingUtilities.invokeLater(() -> scroll.getViewport().setViewPosition(was));
        }
        Set<Editor> open = sheets.stream().map(Sheet::editor).collect(Collectors.toSet());
        watched.retainAll(open);
        page.forget(open);
        for (Sheet each : sheets) {
            if (watched.add(each.editor())) {
                each.editor().onChange(() -> {
                    if (desk.shown() == each) {
                        refresh();
                    }
                });
            }
        }
        refreshing = true;
        while (tabs.getTabCount() > sheets.size()) {
            tabs.removeTabAt(tabs.getTabCount() - 1);
        }
        for (int i = 0; i < sheets.size(); i++) {
            if (i == tabs.getTabCount()) {
                JPanel nothing = new JPanel();
                nothing.setPreferredSize(new Dimension(0, 0));   // the page below is for whichever tab is chosen
                tabs.addTab("", nothing);
                tabs.setTabComponentAt(i, new Tab());
            }
            ((Tab) tabs.getTabComponentAt(i)).show(sheets.get(i));
        }
        tabs.setSelectedIndex(sheets.indexOf(now));
        refreshing = false;
        refresh();
    }

    /** A document's name, and what closes it. */
    private final class Tab extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JLabel name = new JLabel();
        private transient Sheet sheet;

        Tab() {
            super(new FlowLayout(FlowLayout.LEADING, 4, 0));
            setOpaque(false);
            JButton close = compact(new JButton("\u00d7"));
            close.setMargin(new Insets(0, 3, 0, 3));
            close.setBorderPainted(false);
            close.setContentAreaFilled(false);
            close.setToolTipText(commands.close.tip());
            close.getAccessibleContext().setAccessibleName("Close");
            close.addActionListener(e -> desk.close(sheet));
            add(name);
            add(close);
        }

        void show(Sheet now) {
            sheet = now;
            String words = (now.editor().unsaved() ? "\u2022 " : "") + now.name();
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

    /** Shows how the text at the cursor is, on the bar. */
    void refresh() {
        refreshing = true;
        Editor.Now now = editor().now();
        style.setSelectedIndex(now.style().ordinal());
        set(font, now.look().font());
        set(size, Commands.size(now.look().size()));
        buttons.forEach((command, button) -> {
            if (command.on() != null) {
                button.setSelected(command.on().test(now));
            }
        });
        buttons.get(commands.undo).setEnabled(now.canUndo());
        buttons.get(commands.redo).setEnabled(now.canRedo());
        int at = tabs.getSelectedIndex();
        if (at >= 0) {
            ((Tab) tabs.getTabComponentAt(at)).show(desk.shown());
        }
        percent.setText(page.percent() + "%");
        refreshing = false;
        counting.restart();   // once the typing stops for a moment
    }

    private static void set(JComboBox<String> box, String now) {
        if (!now.equals(box.getSelectedItem())) {
            box.setSelectedItem(now);
        }
    }

    void count() {
        status.setText(Commands.status(desk.shown()));
        status.setToolTipText(Commands.counted(editor().counts()));
    }

    private void say(String words) {
        note.setText(words.isEmpty() ? " " : words);
        note.setToolTipText(words.isEmpty() ? null : words);
    }

    // ---- what only a screen can do ----------------------------------------------------------

    @Override
    public void copy() {
        if (editor().selected()) {
            try {
                clipboard.get().setContents(new PageTransfer.Copied(editor().copied()), null);
            } catch (IllegalStateException e) {
                say("Another program is using the clipboard. Try again in a moment.");
            }
        }
    }

    @Override
    public void cut() {
        if (editor().selected()) {
            copy();
            editor().delete(true, false);
        }
    }

    private Clipped clipped() {
        try {
            return PageTransfer.read(clipboard.get().getContents(null));
        } catch (IllegalStateException e) {
            return PageTransfer.read(null);
        }
    }

    @Override
    public void paste() {
        desk.paste(clipped());
    }

    @Override
    public void pastePlain() {
        desk.pastePlain(clipped());
    }

    /** What's dropped goes where the pointer is. Files that aren't pictures are opened. */
    private void dropped(Clipped clipped) {
        if (clipped.files() != null && !clipped.files().isEmpty()) {
            Point at = page.getMousePosition();
            if (at != null) {
                PageStack stack = page.stack();
                PageStack.At on = stack.at(at.x, at.y);
                editor().click(on.page(), on.x(), on.y(), false);
            }
            desk.dropped(clipped.files());
        } else {
            desk.paste(clipped);
        }
        page.requestFocusInWindow();
    }

    @Override
    public void zoom(int step) {
        if (step == 0) {
            zoomTo(0);
            return;
        }
        int now = page.percent();
        List<Integer> all = PageStack.ZOOMS;
        zoomTo(step > 0 ? all.stream().filter(each -> each > now).findFirst().orElse(all.getLast())
                : all.reversed().stream().filter(each -> each < now).findFirst().orElse(all.getFirst()));
    }

    private void zoomTo(int now) {
        page.zoom(now);
        percent.setText(page.percent() + "%");
    }

    @Override
    public void print() {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(desk.shown().name());
        job.setPageable(new PagePrinter(editor().layout()));
        if (!job.printDialog()) {
            return;
        }
        say("Printing\u2026");
        // The pages are as they are now, whatever's typed meanwhile.
        Thread.ofPlatform().name("dverba-printing").start(() -> {
            String said;
            try {
                job.print();
                said = "Sent to the printer.";
            } catch (PrinterException | RuntimeException e) {
                said = "It couldn't be printed" + (e.getMessage() == null ? "." : ": " + e.getMessage());
            }
            String words = said;
            SwingUtilities.invokeLater(() -> say(words));
        });
    }

    // ---- finding ----------------------------------------------------------------------------

    private JComponent findBar() {
        findWords.getAccessibleContext().setAccessibleName("Find");
        replaceWith.getAccessibleContext().setAccessibleName("Replace with");
        findWords.addActionListener(e -> findNext(true));
        replaceWith.addActionListener(e -> replace());
        finding.add(new JLabel("Find"));
        finding.add(findWords);
        finding.add(small("Previous", () -> findNext(false)));
        finding.add(small("Next", () -> findNext(true)));
        finding.add(matchCase);
        finding.add(wholeWords);
        finding.add(new JLabel("Replace with"));
        finding.add(replaceWith);
        finding.add(small("Replace", this::replace));
        finding.add(small("Replace All", this::replaceAll));
        finding.add(small("Done", this::endFind));
        finding.setVisible(false);
        // It goes onto a second line in a narrow window.
        JPanel wraps = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getPreferredSize() {
                if (!finding.isVisible()) {
                    return new Dimension(0, 0);
                }
                int wide = VerbaView.this.getWidth() == 0 ? 800 : VerbaView.this.getWidth();
                int x = 4;
                int lines = 1;
                int high = 0;
                for (Component each : finding.getComponents()) {
                    Dimension size = each.getPreferredSize();
                    if (x + size.width + 4 > wide) {
                        x = 4;
                        lines++;
                    }
                    x += size.width + 4;
                    high = Math.max(high, size.height);
                }
                return new Dimension(wide, lines * (high + 3) + 3);
            }
        };
        wraps.add(finding);
        Keys.bind(finding, WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, KeyStroke.getKeyStroke("ESCAPE"), this::endFind);
        return wraps;
    }

    private static JButton small(String words, Runnable run) {
        JButton button = compact(new JButton(words));
        button.addActionListener(e -> run.run());
        return button;
    }

    @Override
    public void find() {
        String chosen = editor().copied().text();
        if (!chosen.isBlank() && chosen.length() < 100 && chosen.indexOf('\n') < 0) {
            findWords.setText(chosen);
        }
        finding.setVisible(true);
        revalidate();
        findWords.requestFocusInWindow();
        findWords.selectAll();
    }

    private void endFind() {
        finding.setVisible(false);
        revalidate();
        page.requestFocusInWindow();
    }

    private Finder finder() {
        return new Finder(findWords.getText(), matchCase.isSelected(), wholeWords.isSelected());
    }

    @Override
    public void findNext(boolean forward) {
        if (findWords.getText().isEmpty()) {
            find();
            return;
        }
        say(editor().find(finder(), forward) ? "" : "There's no \u201c" + findWords.getText() + "\u201d in this document.");
    }

    private void replace() {
        if (!findWords.getText().isEmpty()) {
            say(editor().replace(finder(), replaceWith.getText()) ? "" : "There are no more.");
        }
    }

    private void replaceAll() {
        if (!findWords.getText().isEmpty()) {
            int count = editor().replaceAll(finder(), replaceWith.getText());
            say(count == 0 ? "There are none to replace." : "Replaced " + count + ".");
        }
    }
}
