package com.dframework.dpaint.swing;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PictureFile.Kind;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Words;
import java.awt.Color;
import java.awt.Component;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JColorChooser;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Asks a person, with Swing's own dialogs. */
final class SwingDialogs implements Dialogs {

    private final Supplier<? extends Component> owner;
    private File folder;

    SwingDialogs(Supplier<? extends Component> owner) {
        this.owner = owner;
        Path mine = Document.picturesFolder();
        this.folder = mine == null ? null : mine.toFile();
    }

    @Override
    public Path open() {
        JFileChooser chooser = new JFileChooser(folder);
        chooser.setDialogTitle("Open a Picture");
        chooser.setFileFilter(new FileNameExtensionFilter("Pictures (PNG, JPEG, GIF, ORA)", "png", "jpg", "jpeg",
                "jfif", "gif", "ora"));
        if (chooser.showOpenDialog(owner.get()) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        folder = chooser.getCurrentDirectory();
        return chooser.getSelectedFile().toPath();
    }

    @Override
    public Path saveAs(Document document) {
        File start = document.folder() == null ? folder : document.folder().toFile();
        JFileChooser chooser = new JFileChooser(start);
        chooser.setDialogTitle("Save the Picture As");
        chooser.setAcceptAllFileFilterUsed(false);
        Map<FileFilter, Kind> kinds = new LinkedHashMap<>();
        kinds.put(new FileNameExtensionFilter("PNG picture (*.png)", "png"), Kind.PNG);
        kinds.put(new FileNameExtensionFilter("JPEG picture (*.jpg)", "jpg", "jpeg", "jfif"), Kind.JPEG);
        kinds.put(new FileNameExtensionFilter("GIF, which can be animated (*.gif)", "gif"), Kind.GIF);
        kinds.put(new FileNameExtensionFilter("ORA, which keeps the layers (*.ora)", "ora"), Kind.ORA);
        kinds.keySet().forEach(chooser::addChoosableFileFilter);
        kinds.forEach((filter, kind) -> {
            if (kind == Kind.of(document.suggestedName())) {
                chooser.setFileFilter(filter);
            }
        });
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), document.suggestedName()));
        // Choosing another kind changes the name to match.
        chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
            String name = chooser.getUI() instanceof javax.swing.plaf.basic.BasicFileChooserUI ui ? ui.getFileName() : null;
            if (name != null && !name.isBlank()) {
                chooser.setSelectedFile(new File(chooser.getCurrentDirectory(),
                        PictureFile.named(new File(name).getName(), kinds.get(chooser.getFileFilter()))));
            }
        });
        while (chooser.showSaveDialog(owner.get()) == JFileChooser.APPROVE_OPTION) {
            folder = chooser.getCurrentDirectory();
            Path chosen = chooser.getSelectedFile().toPath();
            String name = chosen.getFileName().toString();
            if (Kind.of(name) == null) {
                chosen = chosen.resolveSibling(PictureFile.named(name, kinds.get(chooser.getFileFilter())));
            }
            if (!Files.exists(chosen) || JOptionPane.showConfirmDialog(owner.get(), chosen.getFileName()
                    + " is there already. Replace it?", "Save As", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) {
                return chosen;
            }
        }
        return null;
    }

    @Override
    public Unsaved unsaved(String name) {
        Object[] choices = {"Save", "Don't Save", "Cancel"};
        int chosen = JOptionPane.showOptionDialog(owner.get(), "Save the changes to " + name + "?", "Not Saved",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, choices, choices[0]);
        return chosen == 0 ? Unsaved.SAVE : chosen == 1 ? Unsaved.DISCARD : Unsaved.CANCEL;
    }

    @Override
    public Boolean grow(String question) {
        Object[] choices = {"Make It Larger", "Keep Its Size", "Cancel"};
        int chosen = JOptionPane.showOptionDialog(owner.get(), question, "Paste",
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, choices, choices[0]);
        return chosen == 0 ? Boolean.TRUE : chosen == 1 ? Boolean.FALSE : null;
    }

    @Override
    public boolean size(String title, NewSize size, boolean scaling) {
        SizeForm form = new SizeForm(size, scaling);
        if (JOptionPane.showConfirmDialog(owner.get(), form, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return false;
        }
        form.finish();
        return true;
    }

    @Override
    public Boolean filters(boolean animated, Consumer<Filters> show) {
        FiltersForm form = new FiltersForm(animated, show);
        JOptionPane pane = new JOptionPane(form, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        if (!aside(pane, "Filters")) {
            form.stop();
            return null;
        }
        form.finish();
        return animated && form.every.isSelected();
    }

    @Override
    public Boolean shadow(Shadow last, boolean part, boolean animated, Consumer<Shadow> show) {
        ShadowForm form = new ShadowForm(last, animated, show, this::colour);
        JOptionPane pane = new JOptionPane(form, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        if (!aside(pane, part ? "Shadow of the Selected Part" : "Shadow of This Layer")) {
            form.stop();
            return null;
        }
        form.finish();
        return animated && form.every.isSelected();
    }

    /** Asks at the right of the window, where it hides less of the picture. Answers whether it was OK. */
    private boolean aside(JOptionPane pane, String title) {
        JDialog dialog = pane.createDialog(owner.get(), title);
        Window window = SwingUtilities.getWindowAncestor(owner.get());
        if (window != null) {
            dialog.setLocation(Math.max(window.getX(), window.getX() + window.getWidth() - dialog.getWidth() - 20),
                    window.getY() + Math.max(0, (window.getHeight() - dialog.getHeight()) / 2));
        }
        dialog.setVisible(true);
        dialog.dispose();
        return Integer.valueOf(JOptionPane.OK_OPTION).equals(pane.getValue());
    }

    @Override
    public Timing timing(Timing now, boolean several) {
        TimingForm form = new TimingForm(now, several);
        return JOptionPane.showConfirmDialog(owner.get(), form, "Speed and Repeats", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION ? form.timing() : null;
    }

    @Override
    public Words words(Words last, Consumer<Words> show) {
        WordsForm form = new WordsForm(last, show, this::colour);
        JOptionPane pane = new JOptionPane(form, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION) {
            private static final long serialVersionUID = 1L;

            @Override
            public void selectInitialValue() {
                form.text.requestFocusInWindow();
            }
        };
        boolean wanted = aside(pane, "Text");
        form.stop();
        return wanted ? form.words() : null;
    }

    @Override
    public Gradient gradient(Gradient last, boolean part) {
        GradientForm form = new GradientForm(last, part, this::colour);
        return JOptionPane.showConfirmDialog(owner.get(), form, "Gradient", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION ? form.gradient() : null;
    }

    @Override
    public Integer colour(int now) {
        Color chosen = JColorChooser.showDialog(owner.get(), "Choose a Colour", new Color(now), false);
        return chosen == null ? null : chosen.getRGB() & 0xFFFFFF;
    }

    @Override
    public void say(String title, String words) {
        JOptionPane.showMessageDialog(owner.get(), words, title, JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void problem(String title, String why) {
        JOptionPane.showMessageDialog(owner.get(), why, title, JOptionPane.ERROR_MESSAGE);
    }
}
