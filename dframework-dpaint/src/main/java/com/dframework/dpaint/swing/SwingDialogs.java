package com.dframework.dpaint.swing;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.PictureFile.Kind;
import java.awt.Color;
import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;
import javax.swing.JColorChooser;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Asks a person, with Swing's own dialogs. */
final class SwingDialogs implements Dialogs {

    private final Supplier<? extends Component> owner;
    private File folder;

    SwingDialogs(Supplier<? extends Component> owner) {
        this.owner = owner;
    }

    @Override
    public Path open() {
        JFileChooser chooser = new JFileChooser(folder);
        chooser.setDialogTitle("Open a Picture");
        chooser.setFileFilter(new FileNameExtensionFilter("Pictures (PNG, JPEG, GIF)", "png", "jpg", "jpeg", "jfif", "gif"));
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
        FileNameExtensionFilter png = new FileNameExtensionFilter("PNG picture (*.png)", "png");
        FileNameExtensionFilter jpeg = new FileNameExtensionFilter("JPEG picture (*.jpg)", "jpg", "jpeg", "jfif");
        chooser.addChoosableFileFilter(png);
        chooser.addChoosableFileFilter(jpeg);
        chooser.setFileFilter(Kind.of(document.suggestedName()) == Kind.JPEG ? jpeg : png);
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), document.suggestedName()));
        // Choosing the other kind changes the name to match.
        chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
            String name = chooser.getUI() instanceof javax.swing.plaf.basic.BasicFileChooserUI ui ? ui.getFileName() : null;
            if (name != null && !name.isBlank()) {
                chooser.setSelectedFile(new File(chooser.getCurrentDirectory(),
                        PictureFile.named(new File(name).getName(), chooser.getFileFilter() == jpeg ? Kind.JPEG : Kind.PNG)));
            }
        });
        while (chooser.showSaveDialog(owner.get()) == JFileChooser.APPROVE_OPTION) {
            folder = chooser.getCurrentDirectory();
            Path chosen = chooser.getSelectedFile().toPath();
            String name = chosen.getFileName().toString();
            if (Kind.of(name) == null) {
                chosen = chosen.resolveSibling(PictureFile.named(name, chooser.getFileFilter() == jpeg ? Kind.JPEG : Kind.PNG));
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
