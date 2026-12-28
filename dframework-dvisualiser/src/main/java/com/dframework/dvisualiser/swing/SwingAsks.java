package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.SheetDesk;
import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Asks about files, with Swing's own dialogs. */
final class SwingAsks implements SheetDesk.Asks {

    private final Supplier<? extends Component> owner;
    private File folder;

    SwingAsks(Supplier<? extends Component> owner) {
        this.owner = owner;
    }

    private static JFileChooser chooser(String title, File start) {
        JFileChooser chooser = new JFileChooser(start);
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("DVisualiser equations (*" + SheetDesk.ENDING + ")",
                SheetDesk.ENDING.substring(1)));
        return chooser;
    }

    @Override
    public Path open() {
        JFileChooser chooser = chooser("Open Equations", folder);
        if (chooser.showOpenDialog(owner.get()) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        folder = chooser.getCurrentDirectory();
        return chooser.getSelectedFile().toPath();
    }

    @Override
    public Path saveAs(String name, Path from) {
        JFileChooser chooser = chooser("Save the Equations As", from == null ? folder : from.toFile());
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), name));
        while (chooser.showSaveDialog(owner.get()) == JFileChooser.APPROVE_OPTION) {
            folder = chooser.getCurrentDirectory();
            Path typed = chooser.getSelectedFile().toPath();
            Path chosen = typed.resolveSibling(SheetDesk.named(typed.getFileName().toString()));
            if (!Files.exists(chosen) || JOptionPane.showConfirmDialog(owner.get(), chosen.getFileName()
                    + " is there already. Replace it?", "Save As", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) {
                return chosen;
            }
        }
        return null;
    }

    @Override
    public SheetDesk.Unsaved unsaved(String name) {
        Object[] choices = {"Save", "Don't Save", "Cancel"};
        int chosen = JOptionPane.showOptionDialog(owner.get(), "Save the changes to " + name + "?", "Not Saved",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, choices, choices[0]);
        return chosen == 0 ? SheetDesk.Unsaved.SAVE : chosen == 1 ? SheetDesk.Unsaved.DISCARD : SheetDesk.Unsaved.CANCEL;
    }

    @Override
    public void problem(String title, String why) {
        JOptionPane.showMessageDialog(owner.get(), why, title, JOptionPane.ERROR_MESSAGE);
    }
}
