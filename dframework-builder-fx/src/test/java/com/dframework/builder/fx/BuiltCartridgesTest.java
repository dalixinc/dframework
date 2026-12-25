package com.dframework.builder.fx;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.prefs.Preferences;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.DesignFile;
import com.dframework.builder.DesignStore;
import com.dframework.builder.Examples;
import com.dframework.core.audit.AuditLog;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.fx.table.DTableView;

/** Built Cartridges on the JavaFX Outlook bar: found in a temporary Cartridges folder, run on a temporary bookshop. */
class BuiltCartridgesTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/built-fx-"
            + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final List<String> asked = new ArrayList<>();
    private final List<Runnable> cleanUp = new ArrayList<>();

    @TempDir
    Path dir;

    @BeforeAll
    static void startJavaFx() {
        Fx.start();
    }

    @AfterEach
    void forget() throws Exception {
        Fx.run(() -> {
            cleanUp.forEach(Runnable::run);
            host.disposeAll();
        });
        Fx.closeAll();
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

        List<FxPlugin> plugins = new BuiltCartridges(store(), sample()).plugins(skipped::add);

        assertThat(plugins).extracting(FxPlugin::id).containsExactly(BuilderInfo.builtId("book-api"),
                BuilderInfo.builtId("book-finder"));
        FxPlugin bookFinder = plugins.get(1);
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
    void theHostFindsThemThroughTheirSource() throws Exception {
        // The JavaFX demo finds BuiltCartridges through ServiceLoader; it looks in the real folder, so this only
        // checks it's listed as a source, not what it finds.
        assertThat(java.util.ServiceLoader.load(com.dframework.fx.plugin.FxPluginSource.class).stream()
                .map(p -> p.type().getName())).contains(BuiltCartridges.class.getName());
    }

    @Test
    void runsItsPageAndShowsWhatsBeenSavedSinceWhenShownAgain() throws Exception {
        Path file = store().save(Examples.bookFinder());
        BuiltCartridgeView view = start(new BuiltCartridgePlugin(file, Examples.bookFinder(), sample()));
        CartridgeView running = Fx.on(view::running);
        assertThat(running).isNotNull();
        assertThat(Fx.on(() -> running.control("find"))).isPresent();

        Fx.run(() -> ((Button) running.control("find").orElseThrow()).fire());
        Fx.await(() -> !running.isRunning()
                && !((DTableView<?>) running.control("results").orElseThrow()).getItems().isEmpty());
        assertThat(audit.recent(BuilderInfo.builtId("book-finder"))).extracting(AuditLog.Entry::action)
                .contains("query");

        CartridgeDesign changed = Examples.bookFinder().withWidgets(Examples.bookFinder().widgets().stream()
                .filter(w -> !w.id().equals("clear")).toList());
        DesignFile.save(changed, file);
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().plusSeconds(5)));
        Fx.run(view::reloadIfChanged);
        CartridgeView now = Fx.on(view::running);
        assertThat(now).isNotSameAs(running);
        assertThat(Fx.on(() -> now.control("clear"))).isEmpty();
        assertThat(Fx.on(() -> now.control("find"))).isPresent();
    }

    @Test
    void oneThatIsntFinishedSaysWhatsLeftAndOffersTheBuilder() throws Exception {
        CartridgeDesign half = Examples.bookFinder().withConnectors(List.of());
        Path file = store().save(half);
        BuiltCartridgeView view = start(new BuiltCartridgePlugin(file, half, sample()));

        assertThat(Fx.on(view::running)).isNull();
        assertThat(Fx.on(() -> Fx.text(view))).startsWith("Book Finder isn't finished yet:").contains("books");
        Button edit = Fx.on(() -> Fx.button(view, "Edit in Cartridge Builder"));
        assertThat(edit).isNotNull();
        Fx.run(edit::fire);
        assertThat(asked).containsExactly("open " + BuilderInfo.ID + " " + Map.of(CartridgeBuilderPlugin.OPEN_FILE,
                file.toString()));

        Files.delete(file);
        Fx.run(view::reloadIfChanged);
        assertThat(Fx.on(() -> Fx.text(view))).contains("isn't there any more");
    }

    @Test
    void theBuilderOpensADesignItsAskedTo() throws Exception {
        Path file = store().save(Examples.bookApi());
        CartridgeBuilderPlugin plugin = new CartridgeBuilderPlugin(store(), sample());
        FxPluginPane pane = Fx.on(() -> {
            FxPluginPane p = host.mount(plugin);
            p.start();
            Fx.show(p);
            return p;
        });
        assertThat(Fx.on(() -> plugin.onRequest(Map.of(CartridgeBuilderPlugin.OPEN_FILE, file.toString()))))
                .isTrue();
        BuilderView builder = Fx.on(() -> (BuilderView) pane.getView().orElseThrow());
        assertThat(Fx.on(() -> builder.draft().design())).isEqualTo(Examples.bookApi());
        assertThat(Fx.on(() -> plugin.onRequest(Map.of("pid", "1")))).as("not a request it knows").isFalse();
    }

    @Test
    void savingInTheFolderAsksTheHostToFindItAndSaysWhere() throws Exception {
        BuilderView builder = Fx.on(() -> {
            FxPluginContext ctx = context(new CartridgeBuilderPlugin(store(), sample()));
            BuilderView v = new BuilderView(ctx, store(), new CartridgeEngine(ctx, sample(), name -> null));
            Fx.show(v);
            cleanUp.add(v::dispose);
            return v;
        });
        assertThat(Fx.on(builder::save)).contains(store().fileFor(Examples.bookFinder()));
        assertThat(asked).containsExactly("canOpen " + BuilderInfo.builtId("book-finder"), "findNewPlugins");

        Path elsewhere = dir.resolve("elsewhere.json");
        DesignFile.save(Examples.bookApi(), elsewhere);
        asked.clear();
        Fx.on(() -> {
            builder.open(Examples.bookApi(), elsewhere);
            return builder.save();
        });
        assertThat(asked).as("not where the bar looks").isEmpty();
    }

    private BuiltCartridgeView start(BuiltCartridgePlugin plugin) throws Exception {
        return Fx.on(() -> {
            Node made = plugin.createView(context(plugin));
            Fx.show(made);
            cleanUp.add(plugin::dispose);
            return (BuiltCartridgeView) made;
        });
    }

    /** A host that keeps what it's asked. */
    private FxPluginContext context(FxPlugin plugin) {
        StackPane node = new StackPane();
        return new FxPluginContext() {
            @Override
            public FxPlugin plugin() {
                return plugin;
            }

            @Override
            public Node node() {
                return node;
            }

            @Override
            public void addCommand(String category, String name, Runnable action) {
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
}
