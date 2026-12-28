package com.dframework.dpaint.swing;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

/** Takes files that are dropped here from a file manager. The files themselves stay where they are. */
final class FileDrop extends TransferHandler {

    private static final long serialVersionUID = 1L;

    private final transient Consumer<List<Path>> dropped;

    FileDrop(Consumer<List<Path>> dropped) {
        this.dropped = dropped;
    }

    @Override
    public boolean canImport(TransferSupport support) {
        if (!support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            return false;
        }
        if (support.isDrop() && (support.getSourceDropActions() & COPY) == COPY) {
            support.setDropAction(COPY);   // a move could have the file manager delete them
        }
        return true;
    }

    @Override
    public boolean importData(TransferSupport support) {
        if (!canImport(support)) {
            return false;
        }
        try {
            List<Path> files = ((List<?>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor)).stream()
                    .map(file -> ((File) file).toPath()).toList();
            // Later, so that a question doesn't hold up the file manager.
            SwingUtilities.invokeLater(() -> dropped.accept(files));
            return !files.isEmpty();
        } catch (IOException | UnsupportedFlavorException e) {
            return false;
        }
    }
}
