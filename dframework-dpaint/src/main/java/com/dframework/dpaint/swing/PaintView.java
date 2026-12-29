package com.dframework.dpaint.swing;

import com.dframework.dpaint.Area;
import com.dframework.dpaint.Brush;
import com.dframework.dpaint.Clip;
import com.dframework.dpaint.Colours;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.Help;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PaintException;
import com.dframework.dpaint.PictureFile.Opened;
import com.dframework.core.applet.Recent;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Studio;
import com.dframework.dpaint.Tool;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Turn;
import com.dframework.dpaint.Words;
import com.dframework.dpaint.Zoom;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.menu.DContextMenu;
import com.dframework.swing.util.SwingIcons;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/** DPaint's one screen: what to do along the top, what to draw with on the left, and the picture. */
final class PaintView extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String NO_LAYER = "Can't Change the Layers";
    private static final String NO_SHADOW = "Can't Add a Shadow";
    private static final String NO_FRAME = "Can't Change the Frames";

    /** Something that can be done: a button, a key and a command. */
    record Act(String name, Runnable run) {
    }

    private final transient Document document;
    private final transient Studio studio;
    private final transient Dialogs dialogs;
    private final transient Clip clip;
    transient Brush brush = Brush.FIRST;

    final Canvas canvas;
    final JScrollPane scroll;
    final transient Map<Tool, JToggleButton> tools = new EnumMap<>(Tool.class);
    final JSlider slider = new JSlider(1, Brush.THICKEST, Brush.FIRST.thickness());
    final JSpinner thickness = new JSpinner(new SpinnerNumberModel(Brush.FIRST.thickness(), 1, Brush.THICKEST, 1));
    final JCheckBox filled = new JCheckBox("Filled in");
    final JCheckBox matching = new JCheckBox("Similar colours only", Brush.FIRST.matching());
    final JSlider strength = new JSlider(Brush.FAINTEST, 100, Brush.FIRST.strength());
    final JSlider tolerance = new JSlider(0, 100, Brush.FIRST.tolerance());
    private final JLabel strengthIs = new JLabel();
    private final JLabel toleranceIs = new JLabel();
    final JButton gradient = new JButton("Gradient", new GlyphIcon(Gradient.GLYPH));
    final JLabel colour = new JLabel();
    final JButton undo = known("Undo", "undo", "Undo the last change (Ctrl+Z)", this::undo);
    final JButton redo = known("Redo", "redo", "Make it again (Ctrl+Y)", this::redo);
    final JButton crop = button("Crop to it", "success", "Keep only the marked part (Enter)", this::crop);
    final JToggleButton layersShown = new JToggleButton("Layers", true);
    final LayersPanel layers;
    final JToggleButton framesShown = new JToggleButton("Frames");
    final FramesPanel frames;
    private boolean animated;
    final JLabel about = new JLabel();
    final JLabel place = new JLabel(" ", SwingConstants.TRAILING);
    final JButton percent = new JButton("100%");
    private final JButton help = new JButton("Help");
    private final transient List<Act> acts = new ArrayList<>();
    private boolean setting;
    private boolean drawing;
    /** What was last picked, in words, or empty. */
    private String picked = "";
    /** Where words will go once the button is let go, or null. */
    private transient double[] wordsAt;
    private transient Words lastWords = Words.FIRST;
    private transient Shadow lastShadow = Shadow.USUAL;
    private transient Gradient lastGradient = new Gradient(0, Studio.PAPER, false, Gradient.Where.LAYER);

    PaintView(Document document, Dialogs dialogs, Clip clip) {
        super(new BorderLayout());
        this.document = document;
        this.studio = document.studio();
        this.dialogs = dialogs;
        this.clip = clip;
        canvas = new Canvas(studio);
        scroll = new JScrollPane(canvas);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        scroll.getHorizontalScrollBar().setUnitIncrement(20);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEADING, 3, 4));
        top.add(known("New", "new", "Start a blank picture (Ctrl+N)", this::startNew));
        top.add(known("Open", "open", "Open a PNG, JPEG, GIF or ORA (Ctrl+O)", this::open));
        top.add(known("Save", "save", "Save it (Ctrl+S)", this::save));
        top.add(button("Save as", "save", "Save it as a PNG, JPEG, GIF or ORA (Ctrl+Shift+S)", this::saveAs));
        top.add(Box.createHorizontalStrut(1));
        top.add(undo);
        top.add(redo);
        top.add(Box.createHorizontalStrut(1));
        top.add(menu("Edit", "copy", "Cut, copy and paste", () -> editItems(true)));
        top.add(menu("Turn", "refresh", "Rotate or flip the picture, a layer or the selected part", this::turnItems));
        top.add(button("Scale", "expand", "Change the picture's width and height", this::scale));
        top.add(crop);
        top.add(menu("Effects", "theme", "Blur or pixelate a part to hide it, change its colours, or give it a shadow", this::effectItems));
        layersShown.setToolTipText("Show or hide the layers");
        top.add(layersShown);
        framesShown.setToolTipText("Show or hide the frames, to make or change an animation");
        framesShown.addActionListener(e -> refresh());
        top.add(framesShown);
        layers = new LayersPanel(studio, layerActions());
        layersShown.addActionListener(e -> {
            layers.setVisible(layersShown.isSelected());
            revalidate();
        });
        frames = new FramesPanel(studio, frameActions());
        add(top, BorderLayout.NORTH);
        add(layers, BorderLayout.EAST);
        add(left(), BorderLayout.WEST);
        add(scroll, BorderLayout.CENTER);
        add(bottom(), BorderLayout.SOUTH);

        acts.add(new Act("New Picture", this::startNew));
        acts.add(new Act("Open a Picture", this::open));
        acts.add(new Act("Save the Picture", this::save));
        acts.add(new Act("Save the Picture As", this::saveAs));
        acts.add(new Act(Help.DECK.title(), this::help));
        acts.add(new Act("Undo", this::undo));
        acts.add(new Act("Redo", this::redo));
        acts.add(new Act("Scale the Picture", this::scale));
        acts.add(new Act("Filters", this::filters));
        acts.add(new Act("Drop Shadow", this::shadow));
        acts.add(new Act("Gradient", this::gradient));
        acts.add(new Act("Add a Layer", () -> attempt(NO_LAYER, studio::addLayer)));
        acts.add(new Act("Merge the Layer Down", () -> attempt(NO_LAYER, studio::mergeDown)));
        acts.add(new Act("Add a Frame", this::addFrame));
        acts.add(new Act("Copy the Frame", this::copyFrame));
        acts.add(new Act("Delete the Frame", this::removeFrame));
        acts.add(new Act("Speed and Repeats", this::timing));
        acts.add(new Act("Zoom In", () -> zoom(Zoom.in(canvas.zoom()))));
        acts.add(new Act("Zoom Out", () -> zoom(Zoom.out(canvas.zoom()))));
        acts.add(new Act("Zoom to Fit", this::fit));
        acts.add(new Act("Copy the Picture or the Selected Part", this::copy));
        acts.add(new Act("Cut the Picture or the Selected Part", this::cut));
        acts.add(new Act("Paste a Picture", this::paste));
        for (Turn how : Turn.values()) {
            acts.add(new Act(how.label(), () -> turn(how, Turn.What.PICTURE)));
        }
        listenToKeys();
        listenToPointer();
        setTransferHandler(new FileDrop(this::openDropped));
        DContextMenu.addItems(canvas, (target, point) -> {
            List<JMenuItem> items = new ArrayList<>(editItems(false));
            JMenu turn = new JMenu("Turn");
            turnItems().forEach(turn::add);
            items.add(turn);
            return items;
        });
        refresh();
    }

    List<Act> actions() {
        return List.copyOf(acts);
    }

    // ---- laying it out ----------------------------------------------------------------------

    private static JButton button(String words, String icon, String hint, Runnable run) {
        JButton button = new JButton(words);
        button.setToolTipText(hint);
        button.addActionListener(e -> run.run());
        Runnable set = () -> button.setIcon(SwingIcons.small(icon, 16).orElse(null));
        set.run();
        SwingIcons.onChange(set);
        return button;
    }

    /** A button that opens a menu below it. */
    private static JButton menu(String words, String icon, String hint, Supplier<List<? extends JMenuItem>> items) {
        JButton[] button = {null};
        button[0] = button(words + " \u25be", icon, hint, () -> {
            JPopupMenu menu = new JPopupMenu();
            items.get().forEach(menu::add);
            menu.show(button[0], 0, button[0].getHeight());
        });
        return button[0];
    }

    private static JMenuItem item(String words, Runnable run) {
        JMenuItem item = new JMenuItem(words);
        item.addActionListener(e -> run.run());
        return item;
    }

    /** Cut, Copy and Paste. On the right-click menu, their names say how they differ from the ones for text above them. */
    List<JMenuItem> editItems(boolean brief) {
        String what = brief ? "" : studio.isSelection() ? " Selected Part" : " Layer";
        List<JMenuItem> items = List.of(item("Cut" + what, this::cut), item("Copy" + what, this::copy),
                item(brief ? "Paste" : "Paste Picture", this::paste));
        int[] keys = {KeyEvent.VK_X, KeyEvent.VK_C, KeyEvent.VK_V};
        for (int i = 0; i < keys.length; i++) {
            items.get(i).setAccelerator(KeyStroke.getKeyStroke(keys[i], menuKey()));
        }
        return items;
    }

    List<JMenuItem> effectItems() {
        return List.of(item(Dialogs.FILTERS, this::filters), item(Dialogs.SHADOW, this::shadow));
    }

    /** What can be turned, each with the ways to turn it. */
    List<JMenu> turnItems() {
        return Arrays.stream(Turn.What.values()).map(what -> {
            JMenu menu = new JMenu(what.label());
            for (Turn how : Turn.values()) {
                menu.add(item(how.label(), () -> turn(how, what)));
            }
            menu.setEnabled(what != Turn.What.PART || studio.isSelection());
            return menu;
        }).toList();
    }

    /** A button that's known by its picture alone, which leaves room for the rest in a window 1000 pixels wide. */
    private static JButton known(String words, String icon, String hint, Runnable run) {
        JButton button = button(words, icon, hint, run);
        if (button.getIcon() != null) {
            button.setText(null);
            button.getAccessibleContext().setAccessibleName(words);
        }
        return button;
    }

    private JComponent left() {
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
        ButtonGroup group = new ButtonGroup();
        JPanel choices = new JPanel(new GridLayout(0, 2, 2, 2));
        for (Tool tool : Tool.values()) {
            JToggleButton button = new JToggleButton(tool.label(), new GlyphIcon(tool.glyph()), tool == brush.tool());
            button.setToolTipText(tool.hint());
            compact(button);
            button.addActionListener(e -> choose(tool));
            group.add(button);
            choices.add(button);
            tools.put(tool, button);
        }
        gradient.setToolTipText(Gradient.HINT);
        gradient.addActionListener(e -> gradient());
        compact(gradient);
        choices.add(gradient);
        put(column, choices);

        slider.setPreferredSize(new Dimension(80, slider.getPreferredSize().height));
        slider.getAccessibleContext().setAccessibleName("Thickness");
        slider.addChangeListener(e -> thick(slider.getValue()));
        thickness.addChangeListener(e -> thick((Integer) thickness.getValue()));
        thickness.getAccessibleContext().setAccessibleName("Thickness, in pixels");
        JPanel thick = new JPanel(new BorderLayout(4, 0));
        thick.add(slider, BorderLayout.CENTER);
        thick.add(thickness, BorderLayout.EAST);
        put(column, new JLabel("Thickness"));
        put(column, thick);
        filled.setToolTipText("Fill in rectangles, rounded or not, and ellipses");
        filled.addActionListener(e -> brush = brush.withFilled(filled.isSelected()));
        put(column, filled);
        matching.setToolTipText("Recolour only what's like the colour where you start");
        matching.addActionListener(e -> brush = brush.withMatching(matching.isSelected()));
        put(column, matching);
        put(column, amount(strengthIs, strength, "Strength", "How solid the paint is: less is more see-through",
                now -> brush = brush.withStrength(now)));
        put(column, amount(toleranceIs, tolerance, "Tolerance", "How different a colour can be and still be selected",
                now -> brush = brush.withTolerance(now)));

        colour.setOpaque(true);
        colour.setPreferredSize(new Dimension(44, 24));
        colour.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        JButton more = new JButton("Other\u2026");
        more.setToolTipText("Choose any colour");
        more.addActionListener(e -> {
            Integer chosen = dialogs.colour(brush.colour());
            if (chosen != null) {
                colour(chosen);
            }
        });
        JPanel chosen = new JPanel(new BorderLayout(6, 0));
        chosen.add(colour, BorderLayout.CENTER);
        chosen.add(more, BorderLayout.EAST);
        put(column, new JLabel("Colour"));
        put(column, chosen);
        JPanel palette = new JPanel(new GridLayout(0, Colours.ROW, 2, 2));
        for (int each : Colours.ALL) {
            palette.add(swatch(each));
        }
        put(column, palette);
        JPanel holder = new JPanel(new BorderLayout());
        holder.add(column, BorderLayout.NORTH);
        JScrollPane left = new JScrollPane(holder, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        left.setBorder(BorderFactory.createEmptyBorder());
        left.setPreferredSize(new Dimension(204, 200));
        return left;
    }

    private static void compact(AbstractButton button) {
        button.setHorizontalAlignment(SwingConstants.LEADING);
        button.setMargin(new java.awt.Insets(2, 4, 2, 2));
        button.setIconTextGap(3);
    }

    /** A slider for a percentage, with its name and what it is now. */
    private JPanel amount(JLabel label, JSlider slider, String name, String hint, IntConsumer changed) {
        slider.setPreferredSize(new Dimension(80, slider.getPreferredSize().height));
        slider.setToolTipText(hint);
        slider.getAccessibleContext().setAccessibleName(name);
        slider.addChangeListener(e -> {
            changed.accept(slider.getValue());
            refresh();
        });
        JPanel line = new JPanel(new BorderLayout(4, 0));
        line.add(label, BorderLayout.WEST);
        line.add(slider, BorderLayout.CENTER);
        return line;
    }

    private static void put(JPanel column, JComponent part) {
        part.setAlignmentX(LEFT_ALIGNMENT);
        column.add(part);
        column.add(Box.createVerticalStrut(5));
    }

    private JButton swatch(int rgb) {
        JButton swatch = new JButton(new javax.swing.Icon() {
            @Override
            public void paintIcon(java.awt.Component on, java.awt.Graphics g, int x, int y) {
                g.setColor(new Color(rgb));
                g.fillRect(x, y, getIconWidth(), getIconHeight());
                g.setColor(on.isFocusOwner() ? on.getForeground() : Color.GRAY);
                g.drawRect(x, y, getIconWidth() - 1, getIconHeight() - 1);
            }

            @Override
            public int getIconWidth() {
                return 22;
            }

            @Override
            public int getIconHeight() {
                return 20;
            }
        });
        swatch.setBorder(BorderFactory.createEmptyBorder());
        swatch.setContentAreaFilled(false);
        swatch.setToolTipText(Colours.hex(rgb));
        swatch.getAccessibleContext().setAccessibleName("Colour " + Colours.hex(rgb));
        swatch.addActionListener(e -> colour(rgb));
        return swatch;
    }

    private void help() {
        HelpWindow.open(SwingUtilities.getWindowAncestor(this), Help.DECK);
    }

    private JComponent bottom() {
        JPanel zooms = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 0));
        JButton out = new JButton("\u2212");
        out.setToolTipText("Zoom out (Ctrl+minus)");
        out.addActionListener(e -> zoom(Zoom.out(canvas.zoom())));
        JButton in = new JButton("+");
        in.setToolTipText("Zoom in (Ctrl+plus)");
        in.addActionListener(e -> zoom(Zoom.in(canvas.zoom())));
        percent.setToolTipText("Back to 100% (Ctrl+0)");
        percent.addActionListener(e -> zoom(100));
        JButton fit = new JButton("Fit");
        fit.setToolTipText("Show the whole picture");
        fit.addActionListener(e -> fit());
        zooms.add(place);
        help.setToolTipText(Help.HINT);
        help.addActionListener(e -> help());
        for (JButton each : List.of(out, percent, in, fit, help)) {
            zooms.add(each);
        }
        JPanel line = new JPanel(new BorderLayout(8, 0));
        line.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
        about.setMinimumSize(new Dimension(50, 10));
        line.add(about, BorderLayout.CENTER);
        line.add(zooms, BorderLayout.EAST);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(frames, BorderLayout.NORTH);
        bottom.add(line, BorderLayout.SOUTH);
        return bottom;
    }

    // ---- keys and the pointer ---------------------------------------------------------------

    /** Ctrl, or Command on a Mac. */
    static int menuKey() {
        try {
            return Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        } catch (java.awt.HeadlessException e) {
            return InputEvent.CTRL_DOWN_MASK;
        }
    }

    private void listenToKeys() {
        int ctrl = menuKey();
        int shift = InputEvent.SHIFT_DOWN_MASK;
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_N, ctrl, this::startNew);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_O, ctrl, this::open);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_S, ctrl, this::save);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_S, ctrl | shift, this::saveAs);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_Z, ctrl, this::undo);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_Y, ctrl, this::redo);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_Z, ctrl | shift, this::redo);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_C, ctrl, this::copy);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_X, ctrl, this::cut);
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_V, ctrl, this::paste);
        for (int plus : new int[] {KeyEvent.VK_PLUS, KeyEvent.VK_EQUALS, KeyEvent.VK_ADD}) {
            key(this, WHEN_IN_FOCUSED_WINDOW, plus, ctrl, () -> zoom(Zoom.in(canvas.zoom())));
        }
        for (int minus : new int[] {KeyEvent.VK_MINUS, KeyEvent.VK_SUBTRACT}) {
            key(this, WHEN_IN_FOCUSED_WINDOW, minus, ctrl, () -> zoom(Zoom.out(canvas.zoom())));
        }
        key(this, WHEN_IN_FOCUSED_WINDOW, KeyEvent.VK_0, ctrl, () -> zoom(100));
        key(canvas, WHEN_FOCUSED, KeyEvent.VK_ENTER, 0, () -> {
            if (crop.isEnabled() && !studio.isSelection()) {
                crop();
            }
        });
        for (int delete : new int[] {KeyEvent.VK_DELETE, KeyEvent.VK_BACK_SPACE}) {
            key(canvas, WHEN_FOCUSED, delete, 0, () -> {
                if (studio.isSelection() && !drawing) {
                    attempt("Can't Delete It", studio::clear);
                }
            });
        }
        key(canvas, WHEN_FOCUSED, KeyEvent.VK_ESCAPE, 0, this::cancel);
    }

    private static void key(JComponent on, int when, int code, int modifiers, Runnable run) {
        String name = code + "/" + modifiers;
        on.getInputMap(when).put(KeyStroke.getKeyStroke(code, modifiers), name);
        on.getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                run.run();
            }
        });
    }

    private void listenToPointer() {
        canvas.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        MouseAdapter pointer = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                canvas.requestFocusInWindow();
                if (SwingUtilities.isLeftMouseButton(e) && !drawing) {
                    double[] at = canvas.inPicture(e.getPoint());
                    drawing = true;
                    frames.stop();
                    if (brush.tool().canPick()) {
                        pick(at);
                        return;
                    }
                    wordsAt = brush.tool() == Tool.TEXT && !studio.holds(at[0], at[1]) ? at : null;
                    again(studio.press(brush, at[0], at[1]));
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                where(e.getPoint());
                if (drawing && brush.tool().canPick()) {
                    pick(canvas.inPicture(e.getPoint()));
                } else if (drawing) {
                    again(studio.drag(canvas.inPicture(e.getPoint())));
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (drawing && SwingUtilities.isLeftMouseButton(e)) {
                    drawing = false;
                    studio.release();
                    again(Area.NONE);
                    refresh();
                    if (wordsAt != null) {
                        write(wordsAt[0], wordsAt[1]);
                    }
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                where(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                place.setText(" ");
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (e.isControlDown() || e.isMetaDown()) {
                    int now = canvas.zoom();
                    zoom(e.getWheelRotation() < 0 ? Zoom.in(now) : e.getWheelRotation() > 0 ? Zoom.out(now) : now,
                            e.getPoint());
                } else {
                    scroll.dispatchEvent(SwingUtilities.convertMouseEvent(canvas, e, scroll));
                }
            }
        };
        canvas.addMouseListener(pointer);
        canvas.addMouseMotionListener(pointer);
        canvas.addMouseWheelListener(pointer);
    }

    private void where(Point at) {
        double[] in = canvas.inPicture(at);
        int x = (int) Math.floor(in[0]);
        int y = (int) Math.floor(in[1]);
        boolean inside = x >= 0 && y >= 0 && x < studio.width() && y < studio.height();
        place.setText(inside ? x + ", " + y : " ");
        canvas.setCursor(Cursor.getPredefinedCursor(brush.tool().canMove() && studio.holds(in[0], in[1])
                ? Cursor.MOVE_CURSOR : Cursor.CROSSHAIR_CURSOR));
    }

    private void again(Area area) {
        if (brush.tool() == Tool.CROP || brush.tool().canMove()) {
            canvas.repaint();   // there's a line round what's marked, and a crop darkens all the rest
        } else {
            canvas.show(area);
        }
    }

    // ---- what can be done -------------------------------------------------------------------

    void choose(Tool tool) {
        cancel();
        brush = brush.with(tool);
        picked = "";
        tools.get(tool).setSelected(true);
        refresh();
    }

    void colour(int rgb) {
        brush = brush.withColour(rgb);
        refresh();
    }

    /** Draws with the colour that's here from now on. */
    private void pick(double[] at) {
        int there = studio.colourAt(at[0], at[1]);
        picked = Colours.picked(there);
        if (there >= 0) {
            brush = brush.withColour(there);
        }
        refresh();
    }

    private void thick(int pixels) {
        if (!setting) {
            brush = brush.withThickness(pixels);
            refresh();
        }
    }

    /** Fills the picture, the layer or the selected part with a blend of two colours. */
    void gradient() {
        frames.stop();
        boolean part = studio.isSelection();
        Gradient.Where where = part ? Gradient.Where.PART
                : lastGradient.where() == Gradient.Where.PART ? Gradient.Where.LAYER : lastGradient.where();
        Gradient chosen = dialogs.gradient(new Gradient(brush.colour(), lastGradient.to(), lastGradient.down(), where), part);
        if (chosen != null) {
            lastGradient = chosen;
            attempt("Can't Fill It", () -> studio.blend(chosen));
        }
    }

    /** Stops the line or shape being drawn, or unmarks what's marked. */
    void cancel() {
        drawing = false;
        frames.stop();
        studio.cancel();
        canvas.repaint();
        refresh();
    }

    void undo() {
        drawing = false;
        frames.stop();
        studio.undo();
        changed();
    }

    void redo() {
        drawing = false;
        frames.stop();
        studio.redo();
        changed();
    }

    /** Copies the selected part, or else the layer. */
    void copy() {
        if (!drawing) {
            attempt("Can't Copy", () -> clip.put(studio.copied()));
        }
    }

    /** Copies it, and then takes it away. */
    void cut() {
        if (!drawing) {
            attempt("Can't Cut", () -> {
                clip.put(studio.copied());
                studio.cut();
            });
        }
    }

    /** Pastes what's on the clipboard as a new layer, in the middle of what's seen, ready to be moved. */
    void paste() {
        if (drawing) {
            return;
        }
        attempt("Can't Paste", () -> {
            for (Opened each : clip.take()) {
                String question = studio.tooLarge(each.image());
                Boolean grow = question.isEmpty() ? Boolean.FALSE : dialogs.grow(question);
                if (grow == null) {
                    return;
                }
                Rectangle seen = scroll.getViewport().getViewRect();
                double[] middle = canvas.inPicture(new Point(seen.x + seen.width / 2, seen.y + seen.height / 2));
                studio.paste(each.image(), middle[0], middle[1], grow);
                brush = brush.with(Tool.SELECT);   // which moves it
                picked = "";
                tools.get(Tool.SELECT).setSelected(true);
                changed();
                if (!each.pasteNotice().isEmpty()) {
                    dialogs.say("Paste", each.pasteNotice());
                }
            }
        });
    }

    void turn(Turn how, Turn.What what) {
        if (!drawing) {
            attempt("Can't Turn It", () -> studio.turn(how, what));
        }
    }

    void crop() {
        attempt("Can't Crop", () -> studio.crop());
    }

    void scale() {
        NewSize size = new NewSize(studio.width(), studio.height());
        if (dialogs.size("Scale the Picture", size, true)) {
            attempt("Can't Scale", () -> studio.scale(size.pixelsWide(), size.pixelsHigh()));
        }
    }

    /** Tries filters on the picture, or on the part that's marked. */
    void filters() {
        if (!attempt("Can't Change It", () -> studio.filter(Filters.NONE))) {
            return;
        }
        Boolean everyFrame = dialogs.filters(studio.picture().layers().get(studio.layer()).isAnimated(),
                filters -> attempt("Can't Change It", () -> studio.filter(filters)));
        attempt("Can't Change It", () -> {
            if (everyFrame == null) {
                studio.filter(Filters.NONE);
            }
            studio.keepFilters(Boolean.TRUE.equals(everyFrame));
        });
    }

    /** Tries a shadow of the selected part, or of what's on the layer. */
    void shadow() {
        Shadow[] now = {lastShadow};
        if (drawing || !attempt(NO_SHADOW, () -> studio.shadow(now[0]))) {
            return;
        }
        boolean part = studio.isSelection();
        Boolean everyFrame = dialogs.shadow(now[0], part, !part && studio.picture().layers().get(studio.layer()).isAnimated(),
                tried -> {
                    now[0] = tried;
                    attempt(NO_SHADOW, () -> studio.shadow(tried));
                });
        attempt(NO_SHADOW, () -> {
            if (everyFrame == null) {
                studio.shadow(null);
            } else {
                lastShadow = now[0];
            }
            studio.keepShadow(Boolean.TRUE.equals(everyFrame));
        });
    }

    private void write(double x, double y) {
        Words words = studio.hint().contains("hidden") ? lastWords : dialogs.words(lastWords,
                tried -> attempt("Can't Write There", () -> studio.tryWords(tried, brush.colour(), x, y)));
        if (words == null) {
            attempt("Can't Write There", studio::cancel);
        } else {
            lastWords = words;
            attempt("Can't Write There", () -> studio.write(words, brush.colour(), x, y));
        }
    }

    private void showFrame(int which) {
        boolean marked = !studio.marked().isEmpty();
        studio.showFrame(which);
        canvas.repaint();
        if (marked || !frames.isPlaying()) {
            refresh();
        } else {
            frames.refresh();
        }
    }

    private FramesPanel.Actions frameActions() {
        return new FramesPanel.Actions() {
            @Override
            public void go(int frame) {
                showFrame(frame);
            }

            @Override
            public void add() {
                addFrame();
            }

            @Override
            public void copy() {
                copyFrame();
            }

            @Override
            public void move(int by) {
                attempt(NO_FRAME, () -> studio.moveFrame(by));
            }

            @Override
            public void remove() {
                removeFrame();
            }

            @Override
            public void time() {
                timing();
            }
        };
    }

    void addFrame() {
        attempt(NO_FRAME, studio::addFrame);
    }

    void copyFrame() {
        attempt(NO_FRAME, studio::copyFrame);
    }

    void removeFrame() {
        attempt(NO_FRAME, studio::removeFrame);
    }

    /** Asks how fast the animation is to be, and how often it repeats. */
    void timing() {
        frames.stop();
        boolean ready = studio.picture().isAnimation();
        Timing chosen = ready ? dialogs.timing(Timing.of(studio.picture(), studio.frame()), studio.picture().frames() > 1)
                : Timing.of(studio.picture(), 0);   // which says why it can't be
        if (chosen != null) {
            attempt(NO_FRAME, () -> studio.time(chosen));
        }
    }

    private LayersPanel.Actions layerActions() {
        return new LayersPanel.Actions() {
            @Override
            public void choose(int layer) {
                attempt(NO_LAYER, () -> studio.choose(layer));
            }

            @Override
            public void name(int layer, String name) {
                attempt(NO_LAYER, () -> studio.nameLayer(layer, name));
            }

            @Override
            public void show(int layer, boolean visible) {
                attempt(NO_LAYER, () -> studio.showLayer(layer, visible));
            }

            @Override
            public void fade(int layer, int opacity) {
                attempt(NO_LAYER, () -> studio.fadeLayer(layer, opacity));
            }

            @Override
            public void add() {
                attempt(NO_LAYER, studio::addLayer);
            }

            @Override
            public void copy() {
                attempt(NO_LAYER, studio::copyLayer);
            }

            @Override
            public void remove() {
                attempt(NO_LAYER, studio::removeLayer);
            }

            @Override
            public void move(int by) {
                attempt(NO_LAYER, () -> studio.moveLayer(by));
            }

            @Override
            public void merge() {
                attempt(NO_LAYER, studio::mergeDown);
            }
        };
    }

    void startNew() {
        NewSize size = new NewSize(Studio.USUAL_WIDTH, Studio.USUAL_HEIGHT);
        size.setKept(false);
        if (mayLeave() && dialogs.size("New Picture", size, false)) {
            attempt("Can't Start It", () -> {
                document.start(size.pixelsWide(), size.pixelsHigh(), size.isAnimation());
                framesShown.setSelected(size.isAnimation());
            });
            zoom(100);
        }
    }

    void open() {
        if (!mayLeave()) {
            return;
        }
        Path file = dialogs.open();
        if (file != null) {
            load(file, "");
        }
    }

    /** Opens this file, once the picture that's open can go. */
    void open(Path file) {
        if (mayLeave()) {
            load(file, "");
        }
    }

    /** Opens the first of the files that were dropped on the window. */
    void openDropped(List<Path> files) {
        if (!files.isEmpty() && mayLeave()) {
            load(files.getFirst(), Document.onlyFirst(files));
        }
    }

    private void load(Path file, String more) {
        attempt("Can't Open " + file.getFileName(), () -> {
            String notice = (document.open(file) + " " + more).strip();
            framesShown.setSelected(studio.picture().isAnimation());
            changed();
            fit();
            if (!notice.isEmpty()) {
                dialogs.say(document.name(), notice);
            }
        });
    }

    /** The latest files that were opened or saved. */
    Recent recent() {
        return document.recent();
    }

    /** Saves it, and says whether it's saved now. */
    boolean save() {
        return document.hasFile() ? write(document::save) : saveAs();
    }

    boolean saveAs() {
        Path to = dialogs.saveAs(document);
        return to != null && write(() -> document.saveAs(to));
    }

    /** Saving, which can have something to say about what the file doesn't keep. */
    private interface Saving {
        String save() throws PaintException;
    }

    private boolean write(Saving how) {
        String[] notice = {""};
        boolean saved = attempt("Can't Save", () -> notice[0] = how.save());
        if (saved && !notice[0].isEmpty()) {
            dialogs.say(document.name(), notice[0]);
        }
        return saved;
    }

    /** Whether the picture can go: it's saved, or it doesn't need to be. */
    boolean mayLeave() {
        cancel();
        if (!studio.isChanged()) {
            return true;
        }
        return switch (dialogs.unsaved(document.name())) {
            case SAVE -> save();
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    /** Something that might not be possible. */
    private interface Attempt {
        void run() throws PaintException;
    }

    private boolean attempt(String title, Attempt what) {
        drawing = false;
        frames.stop();
        try {
            what.run();
        } catch (PaintException e) {
            dialogs.problem(title, e.getMessage());
            return false;
        } catch (OutOfMemoryError e) {
            dialogs.problem(title, "There isn't enough memory for a picture this large.");
            return false;
        } finally {
            changed();
        }
        return true;
    }

    /** Anything about the picture could be different. */
    private void changed() {
        canvas.resized();
        refresh();
    }

    private void refresh() {
        setting = true;
        slider.setValue(brush.thickness());
        thickness.setValue(brush.thickness());
        slider.setEnabled(brush.tool().hasThickness());
        thickness.setEnabled(brush.tool().hasThickness());
        filled.setEnabled(brush.tool().canBeFilled());
        filled.setVisible(!brush.tool().canMatch() && !brush.tool().hasStrength() && !brush.tool().hasTolerance());
        strength.getParent().setVisible(brush.tool().hasStrength());
        strengthIs.setText("Strength " + brush.strength() + "%");
        tolerance.getParent().setVisible(brush.tool().hasTolerance());
        toleranceIs.setText("Tolerance " + brush.tolerance() + "%");
        matching.setVisible(brush.tool().canMatch());
        setting = false;
        colour.setBackground(new Color(brush.colour()));
        colour.setToolTipText("The chosen colour: " + Colours.hex(brush.colour()));
        undo.setEnabled(studio.canUndo());
        redo.setEnabled(studio.canRedo());
        crop.setEnabled(!studio.marked().isEmpty());
        Area marked = studio.marked();
        about.setText(document.describe() + (marked.isEmpty() ? "" : ". Marked: "
                + Document.size(marked.width(), marked.height())) + (studio.hint().isEmpty() ? "" : ". " + studio.hint())
                + (picked.isEmpty() ? "" : ". " + picked));
        layers.refresh();
        boolean now = studio.picture().isAnimation();
        if (now && !animated) {
            framesShown.setSelected(true);
        }
        animated = now;
        frames.setVisible(framesShown.isSelected());
        frames.refresh();
    }

    // ---- zooming ----------------------------------------------------------------------------

    void zoom(int to) {
        Rectangle seen = scroll.getViewport().getViewRect();
        zoom(to, new Point(seen.x + seen.width / 2, seen.y + seen.height / 2));
    }

    /** Zooms, and keeps this place on the canvas where it is on the screen. */
    private void zoom(int to, Point still) {
        double[] in = canvas.inPicture(still);
        Point view = scroll.getViewport().getViewPosition();
        canvas.setZoom(to);
        percent.setText(to + "%");
        scroll.getViewport().validate();
        scroll.validate();
        Point now = canvas.onScreen(in[0], in[1]);
        Dimension room = scroll.getViewport().getExtentSize();
        scroll.getViewport().setViewPosition(new Point(
                Math.clamp(view.x + now.x - still.x, 0, Math.max(0, canvas.getWidth() - room.width)),
                Math.clamp(view.y + now.y - still.y, 0, Math.max(0, canvas.getHeight() - room.height))));
    }

    void fit() {
        Dimension room = scroll.getSize();
        zoom(Zoom.fit(studio.width(), studio.height(), Math.max(50, room.width - 4), Math.max(50, room.height - 4)));
    }
}
