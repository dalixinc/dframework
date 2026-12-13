package com.dframework.demo;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;

import com.dframework.core.icon.IconCatalogue;
import com.dframework.core.icon.IconCatalogue.Entry;
import com.dframework.core.icon.IconColour;
import com.dframework.swing.field.DSearchField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.util.SwingIcons;

/**
 * Every icon in Erin's two packs, in any colour, size and theme. Click one to
 * copy its id. Looking through it is also how to check the artwork by eye.
 *
 * <p>A list draws only the rows in view, so icons load as they're scrolled to.
 * The JavaFX showcase's {@code IconsPage} is the same screen.
 */
final class IconsScreen extends JPanel {

    private static final long serialVersionUID = 1L;

    /** What to draw the icons on. */
    enum Backdrop {
        THEME("Current theme"), LIGHT("Light"), DARK("Dark");

        private final String label;

        Backdrop(String label) {
            this.label = label;
        }

        boolean dark() {
            return this == THEME ? SwingIcons.isDark() : this == DARK;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int CELL_WIDTH = 150;   // fits "certificate-inspector"

    final JComboBox<IconCatalogue> pack = new JComboBox<>(IconCatalogue.values());
    final JComboBox<IconColour> colour = new JComboBox<>(IconColour.values());
    final JComboBox<Integer> size = new JComboBox<>();
    final JComboBox<Backdrop> backdrop = new JComboBox<>(Backdrop.values());
    final DSearchField search = new DSearchField("Search icons");
    final JLabel count = new JLabel();
    final JList<Entry> icons = new JList<>(new DefaultListModel<>());
    private final transient Consumer<String> copier;

    IconsScreen() {
        this(id -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(id), null));
    }

    /** @param copier puts an icon's id on the clipboard */
    IconsScreen(Consumer<String> copier) {
        super(new BorderLayout());
        this.copier = copier;

        JPanel choices = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 8));
        add(choices, "Icons", pack);
        add(choices, "Colour", colour);
        add(choices, "Size", size);
        add(choices, "On", backdrop);
        JPanel find = new JPanel(new BorderLayout(12, 0));
        find.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 12));
        find.add(search, BorderLayout.CENTER);
        find.add(count, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout());
        top.add(choices, BorderLayout.NORTH);
        top.add(find, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        icons.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        icons.setVisibleRowCount(-1);   // as many columns as fit
        icons.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        icons.setCellRenderer(new Tile());
        icons.getAccessibleContext().setAccessibleName("Icons");
        add(new JScrollPane(icons), BorderLayout.CENTER);

        JLabel hint = new JLabel("Click an icon, or press Enter, to copy its id.");
        hint.setEnabled(false);
        hint.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        add(hint, BorderLayout.SOUTH);

        pack.addActionListener(e -> showPack());
        colour.addActionListener(e -> icons.repaint());
        size.addActionListener(e -> resizeTiles());
        backdrop.addActionListener(e -> applyBackdrop());
        search.onSearch(text -> find());
        SwingIcons.onChange(this::applyBackdrop);
        icons.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = icons.locationToIndex(e.getPoint());
                if (index >= 0 && icons.getCellBounds(index, index).contains(e.getPoint())) {
                    copy(icons.getModel().getElementAt(index));
                }
            }
        });
        AbstractAction copySelected = new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                if (icons.getSelectedValue() != null) {
                    copy(icons.getSelectedValue());
                }
            }
        };
        icons.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "copy");
        icons.getActionMap().put("copy", copySelected);   // Ctrl+C is bound to "copy" already

        showPack();
        applyBackdrop();
    }

    private static void add(JPanel choices, String text, JComboBox<?> box) {
        JLabel label = new JLabel(text);
        label.setLabelFor(box);
        choices.add(label);
        choices.add(box);
    }

    private IconCatalogue pack() {
        return (IconCatalogue) pack.getSelectedItem();
    }

    /** Offers the chosen pack's sizes, keeping the current one if it has it, and lists its icons. */
    private void showPack() {
        Integer was = (Integer) size.getSelectedItem();
        size.setModel(new DefaultComboBoxModel<>(pack().sizes().toArray(Integer[]::new)));
        size.setSelectedItem(was != null && pack().sizes().contains(was) ? was : pack() == IconCatalogue.JEWELS ? 48 : 32);
        resizeTiles();
        find();
    }

    private void resizeTiles() {
        int pixels = (Integer) size.getSelectedItem();
        icons.setFixedCellWidth(Math.max(CELL_WIDTH, pixels + 24));
        icons.setFixedCellHeight(pixels + 24 + icons.getFontMetrics(icons.getFont()).getHeight());
        icons.repaint();
    }

    private void find() {
        DefaultListModel<Entry> found = new DefaultListModel<>();
        found.addAll(pack().search(search.getText()));
        icons.setModel(found);
        count.setText(found.size() + " of " + pack().entries().size());
    }

    private void applyBackdrop() {
        switch ((Backdrop) backdrop.getSelectedItem()) {
            case THEME -> {
                icons.setBackground(null);
                icons.setForeground(null);
                icons.updateUI();   // puts the theme's own colours back
            }
            case LIGHT -> {
                icons.setBackground(Color.WHITE);
                icons.setForeground(new Color(0x243B50));
            }
            case DARK -> {
                icons.setBackground(new Color(0x1E2A35));
                icons.setForeground(new Color(0xD9E7F2));
            }
        }
        icons.repaint();
    }

    private void copy(Entry entry) {
        try {
            copier.accept(entry.id());
            DToast.success(icons, "Copied " + entry.id());
        } catch (IllegalStateException busy) {
            DToast.error(icons, "The clipboard is busy. Try again.");
        }
    }

    /** The picture of {@code entry} as the choices above have it. */
    Icon picture(Entry entry) {
        int pixels = (Integer) size.getSelectedItem();
        IconColour chosen = (IconColour) colour.getSelectedItem();
        return (pack() == IconCatalogue.JEWELS
                ? SwingIcons.jewel(entry.id(), pixels, chosen)
                : SwingIcons.spectrum(entry.id(), pixels, ((Backdrop) backdrop.getSelectedItem()).dark(), chosen))
                .orElse(null);
    }

    private final class Tile extends DefaultListCellRenderer {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                boolean selected, boolean focused) {
            Entry entry = (Entry) value;
            super.getListCellRendererComponent(list, entry.id(), index, selected, focused);
            setIcon(picture(entry));
            setHorizontalAlignment(SwingConstants.CENTER);
            setHorizontalTextPosition(SwingConstants.CENTER);
            setVerticalTextPosition(SwingConstants.BOTTOM);
            setToolTipText(entry.label() + ", in " + entry.group());
            return this;
        }
    }
}
