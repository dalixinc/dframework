package com.dframework.office.swing;

import com.dframework.office.OfficeInfo;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.DocFile.Kind;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.PageSetup.Paper;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Asks a person, with Swing's own dialogs. */
final class SwingAsks implements Desk.Asks {

    private final Supplier<? extends Component> owner;
    private File folder;
    private Consumer<String> notes = words -> { };

    SwingAsks(Supplier<? extends Component> owner) {
        this.owner = owner;
        Path mine = OfficeInfo.documentsFolder();
        this.folder = mine == null ? null : mine.toFile();
    }

    Component owner() {
        return owner.get();
    }

    /** Where notes are shown. */
    void showNotes(Consumer<String> now) {
        notes = now;
    }

    Path open(String title, FileFilter filter) {
        JFileChooser chooser = new JFileChooser(folder);
        chooser.setDialogTitle(title);
        chooser.setFileFilter(filter);
        if (chooser.showOpenDialog(owner.get()) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        folder = chooser.getCurrentDirectory();
        return chooser.getSelectedFile().toPath();
    }

    @Override
    public Path open() {
        return open("Open a Document", new FileNameExtensionFilter("Documents (rich text and plain text)", "rtf", "txt", "text", "md", "log", "csv"));
    }

    @Override
    public Path picture() {
        return open("Insert a Picture", new FileNameExtensionFilter("Pictures (PNG, JPEG, GIF, BMP)", "png", "jpg", "jpeg", "jfif", "gif", "bmp"));
    }

    @Override
    public Path saveAs(String name, Kind kind, Path in) {
        Map<FileFilter, Kind> kinds = new LinkedHashMap<>();
        kinds.put(new FileNameExtensionFilter("Rich text (*.rtf)", "rtf"), Kind.RICH);
        kinds.put(new FileNameExtensionFilter("Plain text (*.txt)", "txt"), Kind.TEXT);
        JFileChooser chooser = saver("Save As", name, in);
        kinds.forEach((filter, each) -> {
            chooser.addChoosableFileFilter(filter);
            if (each == kind) {
                chooser.setFileFilter(filter);
            }
        });
        // Choosing another kind changes the name to match.
        chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
            String now = chooser.getUI() instanceof javax.swing.plaf.basic.BasicFileChooserUI ui ? ui.getFileName() : null;
            if (now != null && !now.isBlank() && kinds.get(chooser.getFileFilter()) != null) {
                String only = new File(now).getName().replaceFirst("(?i)\\.(rtf|txt)$", "");
                chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), only + kinds.get(chooser.getFileFilter()).ending()));
            }
        });
        return saved(chooser, chosen -> DocFile.named(chosen, kinds.getOrDefault(chooser.getFileFilter(), kind)));
    }

    @Override
    public Path saveAsPdf(String name, Path in) {
        JFileChooser chooser = saver("Save as PDF", name, in);
        chooser.setFileFilter(new FileNameExtensionFilter("PDF (*.pdf)", "pdf"));
        return saved(chooser, chosen -> chosen.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf") ? chosen : chosen + ".pdf");
    }

    JFileChooser saver(String title, String name, Path in) {
        JFileChooser chooser = new JFileChooser(in == null ? folder : in.toFile());
        chooser.setDialogTitle(title);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), name));
        return chooser;
    }

    interface Naming {
        String of(String chosen);
    }

    Path saved(JFileChooser chooser, Naming naming) {
        while (chooser.showSaveDialog(owner.get()) == JFileChooser.APPROVE_OPTION) {
            folder = chooser.getCurrentDirectory();
            Path chosen = chooser.getSelectedFile().toPath();
            Path whole = chosen.resolveSibling(naming.of(chosen.getFileName().toString()));
            if (!Files.exists(whole) || choose(chooser.getDialogTitle(), whole.getFileName() + " is there already. Replace it?", "Replace", "Cancel") == 0) {
                return whole;
            }
        }
        return null;
    }

    /** Words that are long enough to need more than one line. */
    private static JComponent wrapped(String words) {
        JTextArea area = new JTextArea(words);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new JLabel().getFont());
        area.setSize(new Dimension(420, Short.MAX_VALUE));
        area.setPreferredSize(new Dimension(420, area.getPreferredSize().height));
        return area;
    }

    @Override
    public int choose(String title, String words, String... choices) {
        int chosen = JOptionPane.showOptionDialog(owner.get(), wrapped(words), title, JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, choices,
                choices[0]);
        return chosen == JOptionPane.CLOSED_OPTION ? -1 : chosen;
    }

    @Override
    public void problem(String title, String words) {
        JOptionPane.showMessageDialog(owner.get(), wrapped(words), title, JOptionPane.WARNING_MESSAGE);
    }

    @Override
    public void note(String words) {
        notes.accept(words);
    }

    static JPanel form(Object... labelsAndFields) {
        JPanel labels = new JPanel(new GridLayout(0, 1, 0, 6));
        JPanel fields = new JPanel(new GridLayout(0, 1, 0, 6));
        for (int i = 0; i < labelsAndFields.length; i += 2) {
            JLabel label = new JLabel(labelsAndFields[i].toString());
            label.setLabelFor((Component) labelsAndFields[i + 1]);
            labels.add(label);
            fields.add((Component) labelsAndFields[i + 1]);
        }
        JPanel form = new JPanel(new BorderLayout(10, 0));
        form.add(labels, BorderLayout.WEST);
        form.add(fields, BorderLayout.CENTER);
        return form;
    }

    @Override
    public Desk.Link link(Desk.Link now) {
        JTextField words = new JTextField(now.words(), 28);
        JTextField address = new JTextField(now.address(), 28);
        Object[] choices = now.address().isEmpty() ? new Object[] {"OK", "Cancel"} : new Object[] {"OK", "Cancel", "Remove Link"};
        int chosen = JOptionPane.showOptionDialog(owner.get(), form("Words", words, "Web page or email address", address), "Link", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, choices, choices[0]);
        return chosen == 0 ? new Desk.Link(words.getText(), address.getText()) : chosen == 2 ? new Desk.Link(now.words(), "") : null;
    }

    @Override
    public PageSetup pageSetup(PageSetup now) {
        PageForm form = new PageForm(now);
        return JOptionPane.showConfirmDialog(owner.get(), form.panel, "Page Setup", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION
                ? form.page() : null;
    }

    /** The paper and the margins, which are in centimetres. */
    static final class PageForm {
        final JPanel panel;
        final JComboBox<String> paper = new JComboBox<>();
        final JComboBox<String> way = new JComboBox<>(new String[] {"Upright", "Sideways"});
        final List<JSpinner> margins;
        private final PageSetup was;

        PageForm(PageSetup now) {
            was = now;
            for (Paper each : Paper.values()) {
                paper.addItem(each.label());
            }
            if (now.paper() == null) {   // a size with no name, from another program
                paper.addItem("As it is");
            }
            paper.setSelectedIndex(now.paper() == null ? paper.getItemCount() - 1 : now.paper().ordinal());
            way.setSelectedIndex(now.sideways() ? 1 : 0);
            margins = now.margins().stream().map(each -> new JSpinner(new SpinnerNumberModel(each.doubleValue(), 0, 20, 0.1))).toList();
            panel = form("Paper", paper, "Way round", way, "Top margin (cm)", margins.get(0), "Bottom margin (cm)", margins.get(1), "Left margin (cm)",
                    margins.get(2), "Right margin (cm)", margins.get(3));
        }

        PageSetup page() {
            PageSetup on = paper.getSelectedIndex() < Paper.values().length ? was.on(Paper.values()[paper.getSelectedIndex()], way.getSelectedIndex() == 1) : was;
            return on.margins(margins.stream().map(each -> ((Number) each.getValue()).doubleValue()).toList());
        }
    }
}
