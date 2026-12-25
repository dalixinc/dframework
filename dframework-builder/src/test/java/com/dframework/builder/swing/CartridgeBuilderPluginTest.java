package com.dframework.builder.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.DesignFile;
import com.dframework.builder.DesignStore;
import com.dframework.builder.Examples;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.core.audit.AuditLog;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.swing.table.DTable;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;

/** Cartridge Builder's Swing screen, against the sample bookshop in a temporary folder. No internet needed. */
class CartridgeBuilderPluginTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/builder-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private JFrame frame;

    @TempDir
    Path dir;

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            host.disposeAll();
            if (frame != null) {
                frame.dispose();
            }
        });
        settings.removeNode();
    }

    private DesignStore store() {
        return new DesignStore(dir.resolve("cartridges"));
    }

    private BuilderView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(new CartridgeBuilderPlugin(store(), dir.resolve("sample.db")));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            frame = new JFrame();   // toasts need a window to show in
            frame.add(pane);
            frame.setSize(1000, 640);
            return (BuilderView) pane.getView().orElseThrow();
        });
    }

    @Test
    void isInItsOwnGroupAndStartsWithAnExampleThatsReady() throws Exception {
        CartridgeBuilderPlugin plugin = new CartridgeBuilderPlugin();
        assertThat(plugin.category()).isEqualTo("Build");
        assertThat(plugin.id()).isEqualTo(BuilderInfo.ID);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(DPluginHost.discover()).anyMatch(p -> p.id().equals(BuilderInfo.ID));
        BuilderView view = view();
        assertThat(onEdt(() -> view.draft().design())).isEqualTo(Examples.bookFinder());
        assertThat(onEdt(view::problems)).startsWith("Ready.");
        assertThat(onEdt(() -> view.palette().getModel().getSize())).isEqualTo(WidgetKind.values().length);
    }

    @Test
    void wrappedTextOnThePageGetsTheHeightItNeedsFromTheStart() throws Exception {
        javax.swing.LookAndFeel before = javax.swing.UIManager.getLookAndFeel();
        try {
            SwingUtilities.invokeAndWait(() -> ThemeManager.apply(DTheme.FLAT_LIGHT));
            BuilderView view = view();
            onEdt(() -> {
                frame.setSize(840, 560);
                frame.setVisible(true);
                return null;
            });
            Thread.sleep(500);
            onEdt(() -> {
                javax.swing.JList<Widget> page = view.page();
                for (int i = 0; i < page.getModel().getSize(); i++) {
                    java.awt.Component cell = page.getCellRenderer().getListCellRendererComponent(page,
                            page.getModel().getElementAt(i), i, false, false);
                    assertThat(page.getCellBounds(i, i).height).as(page.getModel().getElementAt(i).id())
                            .isEqualTo(cell.getPreferredSize().height);
                }
                return null;
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    javax.swing.UIManager.setLookAndFeel(before);
                } catch (javax.swing.UnsupportedLookAndFeelException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
    }

    @Test
    void widgetsAreDroppedFromThePaletteAndDraggedIntoOrder() throws Exception {
        BuilderView view = view();
        TransferHandler page = onEdt(() -> view.page().getTransferHandler());
        int before = onEdt(() -> view.page().getModel().getSize());
        assertThat(onEdt(() -> page.importData(new TransferHandler.TransferSupport(view.page(),
                new PageTransfer.Dragged("new:output"))))).isTrue();
        assertThat(onEdt(() -> view.page().getModel().getSize())).isEqualTo(before + 1);
        assertThat(onEdt(() -> view.page().getSelectedValue().id())).isEqualTo("output1");
        assertThat(onEdt(view::problems)).startsWith("Ready.");

        // Dragged from the top to the bottom.
        assertThat(onEdt(() -> page.importData(new TransferHandler.TransferSupport(view.page(),
                new PageTransfer.Dragged("move:0"))))).isTrue();
        List<String> ids = onEdt(() -> view.draft().design().widgets().stream().map(Widget::id).toList());
        assertThat(ids.getLast()).isEqualTo("heading1");

        // Nothing but a widget can be dropped on the page.
        Transferable text = new StringSelection("new:table");
        assertThat(onEdt(() -> page.canImport(new TransferHandler.TransferSupport(view.page(), text)))).isFalse();
        assertThat(onEdt(() -> page.importData(new TransferHandler.TransferSupport(view.page(),
                new PageTransfer.Dragged("new:slider"))))).isFalse();
        assertThat(onEdt(() -> view.page().getModel().getSize())).isEqualTo(before + 1);

        // The palette drags the kind that's selected.
        Transferable dragged = onEdt(() -> {
            view.palette().setSelectedValue(WidgetKind.TABLE, false);
            return PageTransfer.fromPalette(view.palette());
        });
        assertThat(PageTransfer.read(dragged)).contains("new:table");
    }

    @Test
    void tryItRunsTheConnectorAndShowsWhatComesBack() throws Exception {
        BuilderView view = view();
        CartridgeView running = onEdt(() -> {
            view.showTryIt();
            return view.running().orElseThrow();
        });
        JButton find = onEdt(() -> (JButton) running.control("find").orElseThrow());
        onEdt(() -> {
            ((DTextField) running.control("title").orElseThrow()).setText("Emm");
            find.doClick();
            return null;
        });
        await(() -> !running.isRunning() && !running.status().startsWith("Running"));
        DTable results = onEdt(() -> (DTable) running.control("results").orElseThrow());
        assertThat(onEdt(results::getRowCount)).isEqualTo(1);
        assertThat(onEdt(() -> results.getValueAt(0, 0))).isEqualTo("Emma");
        assertThat(onEdt(running::status)).startsWith("1 row, in ");
        assertThat(audit.recent()).anyMatch(e -> e.action().equals("query") && e.toJson().contains("'Emm'"));

        // The switch is a value too.
        onEdt(() -> {
            ((DTextField) running.control("title").orElseThrow()).setText("");
            ((DToggleSwitch) running.control("inStock").orElseThrow()).setSelected(true);
            find.doClick();
            return null;
        });
        await(() -> !running.isRunning() && !running.status().startsWith("Running"));
        assertThat(onEdt(results::getRowCount)).isBetween(1, 20);

        onEdt(() -> {
            ((JButton) running.control("clear").orElseThrow()).doClick();
            return null;
        });
        assertThat(onEdt(results::getRowCount)).isZero();
        assertThat(onEdt(() -> running.valueOf("inStock"))).isEqualTo("false");
    }

    @Test
    void aFieldsCheckStopsARunUntilWhatsTypedIsRight() throws Exception {
        BuilderView view = view();
        CartridgeView running = onEdt(() -> {
            view.open(Examples.bookApi(), null);
            view.showTryIt();
            CartridgeView r = view.running().orElseThrow();
            ((DTextField) r.control("book").orElseThrow()).setText("two");
            ((JButton) r.control("ask").orElseThrow()).doClick();
            return r;
        });
        assertThat(onEdt(running::isRunning)).isFalse();
        assertThat(audit.recent()).noneMatch(e -> e.action().equals("request"));
        assertThat(onEdt(() -> ((JTextArea) running.control("answer").orElseThrow()).getText())).isEmpty();
    }

    @Test
    void savesWhereItSaysAndAsksBeforeThrowingChangesAway() throws Exception {
        BuilderView view = view();
        Path saved = onEdt(() -> {
            view.draft().setCartridge("name", "My Finder");
            assertThat(view.draft().isChanged()).isTrue();
            return view.save().orElseThrow();
        });
        assertThat(saved).isEqualTo(store().fileFor(Examples.bookFinder()));
        assertThat(DesignFile.read(saved).name()).isEqualTo("My Finder");
        assertThat(onEdt(() -> view.draft().isChanged())).isFalse();

        onEdt(() -> {
            view.draft().setCartridge("name", "Changed again");
            view.confirmWith((owner, question) -> false);
            view.newDesign();
            assertThat(view.draft().design().name()).isEqualTo("Changed again");
            view.confirmWith((owner, question) -> question.contains("aren't saved"));
            view.newDesign();
            assertThat(view.draft().design().widgets()).isEmpty();
            return null;
        });
        assertThat(Files.list(store().folder())).hasSize(1);
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    private static void await(BooleanSupplier done) throws Exception {
        Thread.sleep(50);
        long deadline = System.currentTimeMillis() + 30_000;
        while (!onEdt(done::getAsBoolean)) {
            assertThat(System.currentTimeMillis()).as("waited too long").isLessThan(deadline);
            Thread.sleep(50);
        }
    }
}
