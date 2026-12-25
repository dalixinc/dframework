package com.dframework.builder.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.DesignFile;
import com.dframework.builder.DesignStore;
import com.dframework.builder.Examples;
import com.dframework.core.audit.AuditLog;
import com.dframework.swing.command.Command;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;

/** Built Cartridges on the Outlook bar: found in a temporary Cartridges folder, run on a temporary sample bookshop. */
class BuiltCartridgesTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/built-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final List<String> asked = new ArrayList<>();
    private final List<JFrame> frames = new ArrayList<>();
    private final List<Runnable> cleanUp = new ArrayList<>();

    @TempDir
    Path dir;

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            cleanUp.forEach(Runnable::run);
            host.disposeAll();
            frames.forEach(JFrame::dispose);
        });
        settings.removeNode();
    }

    private DesignStore store() {
        return new DesignStore(dir.resolve("cartridges"));
    }

    private Path sample() {
        return dir.resolve("sample.db");
    }

    @Test
    void eachSavedDesignIsACartridgeInItsGroupWithItsIcon() throws Exception {
        Path finder = store().save(Examples.bookFinder().with("group", "Bookshop").with("icon", "search"));
        Path api = store().save(Examples.bookApi());
        Files.writeString(store().folder().resolve("half.json"), "{ \"format\": 1,");
        List<String> skipped = new ArrayList<>();

        List<DPlugin> plugins = new BuiltCartridges(store(), sample()).plugins(skipped::add);

        assertThat(plugins).extracting(DPlugin::id).containsExactly(BuilderInfo.builtId("book-api"),
                BuilderInfo.builtId("book-finder"));
        DPlugin bookFinder = plugins.get(1);
        assertThat(bookFinder.name()).isEqualTo("Book Finder");
        assertThat(bookFinder.category()).isEqualTo("Bookshop");
        assertThat(bookFinder.iconId()).isEqualTo("search");
        assertThat(bookFinder.iconUrl()).isNotNull();
        assertThat(bookFinder.source()).contains(finder);
        assertThat(plugins.get(0).category()).isEqualTo(CartridgeDesign.DEFAULT_GROUP);
        assertThat(plugins.get(0).iconId()).isEqualTo(CartridgeDesign.DEFAULT_ICON);
        assertThat(plugins.get(0).source()).contains(api);
        assertThat(skipped).singleElement().asString().startsWith("half.json: This isn't a Cartridge file");
        assertThat(new BuiltCartridges(store(), sample()).plugins(skipped::add)).as("new copies each time")
                .doesNotContain(bookFinder);
    }

    @Test
    void noFolderYetMeansNoCartridges() {
        assertThat(new BuiltCartridges(store(), sample()).plugins(line -> { })).isEmpty();
    }

    @Test
    void runsItsPageAndShowsWhatsBeenSavedSinceWhenShownAgain() throws Exception {
        Path file = store().save(Examples.bookFinder());
        BuiltCartridgeView view = start(new BuiltCartridgePlugin(file, Examples.bookFinder(), sample()));
        CartridgeView running = onEdt(view::running);
        assertThat(running).isNotNull();
        assertThat(onEdt(() -> running.control("find"))).isPresent();

        onEdt(() -> {
            ((JButton) running.control("find").orElseThrow()).doClick();
            return null;
        });
        await(() -> !running.isRunning() && ((DTable) running.control("results").orElseThrow()).getRowCount() > 0);
        assertThat(audit.recent(BuilderInfo.builtId("book-finder"))).extracting(AuditLog.Entry::action)
                .contains("query");

        CartridgeDesign changed = Examples.bookFinder().withWidgets(Examples.bookFinder().widgets().stream()
                .filter(w -> !w.id().equals("clear")).toList());
        DesignFile.save(changed, file);
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().plusSeconds(5)));
        onEdt(() -> {
            view.reloadIfChanged();
            return null;
        });
        CartridgeView now = onEdt(view::running);
        assertThat(now).isNotSameAs(running);
        assertThat(onEdt(() -> now.control("clear"))).isEmpty();
        assertThat(onEdt(() -> now.control("find"))).isPresent();
    }

    @Test
    void oneThatIsntFinishedSaysWhatsLeftAndOffersTheBuilder() throws Exception {
        CartridgeDesign half = Examples.bookFinder().withConnectors(List.of());
        Path file = store().save(half);
        BuiltCartridgeView view = start(new BuiltCartridgePlugin(file, half, sample()));

        assertThat(onEdt(view::running)).isNull();
        assertThat(onEdt(() -> text(view))).startsWith("Book Finder isn't finished yet:").contains("books");
        JButton edit = onEdt(() -> button(view, "Edit in Cartridge Builder"));
        onEdt(() -> {
            edit.doClick();
            return null;
        });
        assertThat(asked).containsExactly("open " + BuilderInfo.ID + " " + Map.of(CartridgeBuilderPlugin.OPEN_FILE,
                file.toString()));

        Files.delete(file);
        onEdt(() -> {
            view.reloadIfChanged();
            return null;
        });
        assertThat(onEdt(() -> text(view))).contains("isn't there any more");
    }

    @Test
    void theBuilderOpensADesignItsAskedTo() throws Exception {
        Path file = store().save(Examples.bookApi());
        CartridgeBuilderPlugin plugin = new CartridgeBuilderPlugin(store(), sample());
        DPluginPane pane = onEdt(() -> {
            DPluginPane p = host.mount(plugin);
            p.start();
            frame(p);
            return p;
        });
        assertThat(onEdt(() -> plugin.onRequest(Map.of(CartridgeBuilderPlugin.OPEN_FILE, file.toString())))).isTrue();
        BuilderView builder = onEdt(() -> (BuilderView) pane.getView().orElseThrow());
        assertThat(onEdt(() -> builder.draft().design())).isEqualTo(Examples.bookApi());
        assertThat(onEdt(() -> plugin.onRequest(Map.of("pid", "1")))).as("not a request it knows").isFalse();
    }

    @Test
    void savingInTheFolderAsksTheHostToFindItAndSaysWhere() throws Exception {
        BuilderView builder = onEdt(() -> {
            PluginContext ctx = context(new CartridgeBuilderPlugin(store(), sample()));
            BuilderView v = new BuilderView(ctx, store(), new com.dframework.builder.CartridgeEngine(ctx, sample(),
                    name -> null));
            frame(v);
            cleanUp.add(v::dispose);
            return v;
        });
        assertThat(onEdt(builder::save)).contains(store().fileFor(Examples.bookFinder()));
        assertThat(asked).containsExactly("canOpen " + BuilderInfo.builtId("book-finder"), "findNewPlugins");

        Path elsewhere = dir.resolve("elsewhere.json");
        DesignFile.save(Examples.bookApi(), elsewhere);
        asked.clear();
        onEdt(() -> {
            builder.open(Examples.bookApi(), elsewhere);
            return builder.save();
        });
        assertThat(asked).as("not where the bar looks").isEmpty();
    }

    private BuiltCartridgeView start(BuiltCartridgePlugin plugin) throws Exception {
        return onEdt(() -> {
            JComponent made = plugin.createView(context(plugin));
            frame(made);
            cleanUp.add(plugin::dispose);
            return (BuiltCartridgeView) made;
        });
    }

    /** Toasts need a window to show in. */
    private void frame(JComponent shown) {
        JFrame frame = new JFrame();
        frame.add(shown);
        frame.setSize(1000, 640);
        frames.add(frame);
    }

    /** A host that keeps what it's asked. */
    private PluginContext context(DPlugin plugin) {
        JPanel component = new JPanel();
        return new PluginContext() {
            @Override
            public DPlugin plugin() {
                return plugin;
            }

            @Override
            public JComponent component() {
                return component;
            }

            @Override
            public void addCommand(Command command) {
            }

            @Override
            public AuditLog auditLog() {
                return audit;
            }

            @Override
            public Preferences preferences() {
                return settings.node(plugin.id());
            }

            @Override
            public boolean canOpen(String pluginId) {
                asked.add("canOpen " + pluginId);
                return false;
            }

            @Override
            public boolean open(String pluginId, Map<String, String> request) {
                asked.add("open " + pluginId + " " + request);
                return true;
            }

            @Override
            public void findNewPlugins() {
                asked.add("findNewPlugins");
            }
        };
    }

    private static String text(java.awt.Container in) {
        for (java.awt.Component c : in.getComponents()) {
            if (c instanceof JTextArea area) {
                return area.getText();
            }
            if (c instanceof java.awt.Container inner) {
                String found = text(inner);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static JButton button(java.awt.Container in, String label) {
        for (java.awt.Component c : in.getComponents()) {
            if (c instanceof JButton b && label.equals(b.getText())) {
                return b;
            }
            if (c instanceof java.awt.Container inner) {
                JButton found = button(inner, label);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void await(java.util.function.BooleanSupplier done) throws Exception {
        long until = System.currentTimeMillis() + 10_000;
        while (!onEdt(done::getAsBoolean)) {
            assertThat(System.currentTimeMillis()).as("finished in time").isLessThan(until);
            Thread.sleep(20);
        }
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
}
