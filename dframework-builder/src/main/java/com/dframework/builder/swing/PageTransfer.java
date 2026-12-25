package com.dframework.builder.swing;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;
import java.io.Serial;
import java.util.Optional;
import java.util.function.IntConsumer;

import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.TransferHandler;

import com.dframework.builder.DesignDraft;
import com.dframework.builder.WidgetKind;

/**
 * Drag and drop for the builder: a widget from the palette onto the page, where it's dropped, and a widget on the
 * page to another place on it. What's dragged is only ever a widget, inside DFramework, so it can't be dropped into
 * another program, and nothing else can be dropped on the page.
 */
final class PageTransfer {

    /** What's dragged: {@code new:field} from the palette, or {@code move:3} on the page. */
    static final DataFlavor FLAVOR = flavor();

    private PageTransfer() {
    }

    /** For the palette: drags a new widget of the kind that's selected. */
    static TransferHandler palette() {
        return new TransferHandler() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public int getSourceActions(JComponent c) {
                return COPY;
            }

            @Override
            protected Transferable createTransferable(JComponent c) {
                return fromPalette((JList<?>) c);
            }
        };
    }

    /** What dragging from the palette drags: a new widget of the selected kind, or nothing. */
    static Transferable fromPalette(JList<?> palette) {
        return palette.getSelectedValue() instanceof WidgetKind k ? new Dragged("new:" + k.key()) : null;
    }

    /**
     * For the page: moves the widget that's dragged, and takes new ones from the palette.
     *
     * @param placed told where a widget was put, to select it
     */
    static TransferHandler page(DesignDraft draft, IntConsumer placed) {
        return new TransferHandler() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public int getSourceActions(JComponent c) {
                return MOVE;
            }

            @Override
            protected Transferable createTransferable(JComponent c) {
                int index = ((JList<?>) c).getSelectedIndex();
                return index < 0 ? null : new Dragged("move:" + index);
            }

            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(FLAVOR);
            }

            @Override
            public boolean importData(TransferSupport support) {
                Optional<String> what = read(support.getTransferable());
                if (what.isEmpty()) {
                    return false;
                }
                int index = support.isDrop() && support.getDropLocation() instanceof JList.DropLocation at
                        ? at.getIndex() : draft.design().widgets().size();
                String w = what.get();
                if (w.startsWith("new:")) {
                    Optional<WidgetKind> kind = WidgetKind.of(w.substring(4));
                    if (kind.isEmpty()) {
                        return false;
                    }
                    placed.accept(draft.add(kind.get(), index));
                    return true;
                }
                if (w.startsWith("move:")) {
                    int from;
                    try {
                        from = Integer.parseInt(w.substring(5));
                    } catch (NumberFormatException e) {
                        return false;
                    }
                    if (from < 0 || from >= draft.design().widgets().size()) {
                        return false;
                    }
                    placed.accept(draft.move(from, index));
                    return true;
                }
                return false;
            }
        };
    }

    static Optional<String> read(Transferable t) {
        try {
            return t.isDataFlavorSupported(FLAVOR) ? Optional.of((String) t.getTransferData(FLAVOR)) : Optional.empty();
        } catch (UnsupportedFlavorException | IOException | ClassCastException e) {
            return Optional.empty();
        }
    }

    /** One dragged widget, readable only by DFramework. */
    record Dragged(String what) implements Transferable {
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] {FLAVOR};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return FLAVOR.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return what;
        }
    }

    private static DataFlavor flavor() {
        try {
            return new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType + ";class=java.lang.String",
                    "A DFramework widget", PageTransfer.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
