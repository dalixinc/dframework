package com.dframework.builder.fx;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

import javafx.scene.control.Button;
import javafx.scene.control.TextArea;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.DesignFile;
import com.dframework.builder.DesignStore;
import com.dframework.builder.Examples;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.core.audit.AuditLog;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.fx.table.DTableView;

/** Cartridge Builder's JavaFX screen, against the sample bookshop in a temporary folder. No internet needed. */
class CartridgeBuilderPluginTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/builder-fx-"
            + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

    @TempDir
    Path dir;

    @BeforeAll
    static void startJavaFx() {
        Fx.start();
    }

    @AfterEach
    void forget() throws Exception {
        Fx.run(host::disposeAll);
        Fx.closeAll();
        settings.removeNode();
    }

    private DesignStore store() {
        return new DesignStore(dir.resolve("cartridges"));
    }

    private BuilderView view() throws Exception {
        return Fx.on(() -> {
            FxPluginPane pane = host.mount(new CartridgeBuilderPlugin(store(), dir.resolve("sample.db")));
            pane.start();
            assertThat(pane.isFailed()).as("view built: " + pane.getFailure()).isFalse();
            Fx.show(pane);
            return (BuilderView) pane.getView().orElseThrow();
        });
    }

    @Test
    void isInItsOwnGroupAndStartsWithAnExampleThatsReady() throws Exception {
        CartridgeBuilderPlugin plugin = new CartridgeBuilderPlugin();
        assertThat(plugin.category()).isEqualTo("Build");
        assertThat(plugin.id()).isEqualTo(BuilderInfo.ID);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).anyMatch(p -> p.id().equals(BuilderInfo.ID));
        BuilderView view = view();
        assertThat(Fx.on(() -> view.draft().design())).isEqualTo(Examples.bookFinder());
        assertThat(Fx.on(view::problems)).startsWith("Ready.");
        assertThat(Fx.on(() -> view.palette().getItems().size())).isEqualTo(WidgetKind.values().length);
        assertThat(Fx.on(() -> view.page().getItems().size())).isEqualTo(Examples.bookFinder().widgets().size());
    }

    @Test
    void widgetsAreDroppedFromThePaletteAndDraggedIntoOrder() throws Exception {
        BuilderView view = view();
        int before = Fx.on(() -> view.page().getItems().size());
        assertThat(Fx.on(() -> view.accept(BuilderView.dragged(WidgetKind.OUTPUT), before))).isTrue();
        assertThat(Fx.on(() -> view.page().getItems().size())).isEqualTo(before + 1);
        assertThat(Fx.on(() -> view.page().getSelectionModel().getSelectedItem().id())).isEqualTo("output1");
        assertThat(Fx.on(view::problems)).startsWith("Ready.");
        assertThat(Fx.on(view.widgetSheet()::heading)).isEqualTo("Output output1");

        // Dragged from the top to the bottom.
        assertThat(Fx.on(() -> view.accept("move:0", before + 1))).isTrue();
        List<String> ids = Fx.on(() -> view.draft().design().widgets().stream().map(Widget::id).toList());
        assertThat(ids.getLast()).isEqualTo("heading1");

        // Nothing but a widget can be dropped on the page.
        assertThat(Fx.on(() -> view.accept("new:slider", 0))).isFalse();
        assertThat(Fx.on(() -> view.accept("move:99", 0))).isFalse();
        assertThat(Fx.on(() -> view.accept("some text", 0))).isFalse();
        assertThat(Fx.on(() -> view.page().getItems().size())).isEqualTo(before + 1);
        assertThat(BuilderView.dragged(WidgetKind.TABLE)).isEqualTo("new:table");
    }

    @Test
    void thePropertySheetChangesTheSelectedWidget() throws Exception {
        BuilderView view = view();
        Fx.run(() -> {
            view.page().getSelectionModel().clearAndSelect(0);
            ((javafx.scene.control.TextField) view.widgetSheet().control("Text")).setText("My own finder");
        });
        assertThat(Fx.on(() -> view.draft().design().widgets().getFirst().value("text"))).isEqualTo("My own finder");
        assertThat(Fx.on(view::savedText)).isEqualTo("Not saved");
    }

    @Test
    void tryItRunsTheConnectorAndShowsWhatComesBack() throws Exception {
        BuilderView view = view();
        CartridgeView running = Fx.on(() -> {
            view.showTryIt();
            return view.running().orElseThrow();
        });
        Button find = Fx.on(() -> (Button) running.control("find").orElseThrow());
        Fx.run(() -> {
            ((DTextField) running.control("title").orElseThrow()).setText("Emm");
            find.fire();
        });
        Fx.await(() -> !running.isRunning() && !running.status().startsWith("Running"));
        @SuppressWarnings("unchecked")
        DTableView<List<String>> results = Fx.on(() -> (DTableView<List<String>>) running.control("results")
                .orElseThrow());
        assertThat(Fx.on(() -> results.getItems().size())).isEqualTo(1);
        assertThat(Fx.on(() -> results.getItems().getFirst().getFirst())).isEqualTo("Emma");
        assertThat(Fx.on(running::status)).startsWith("1 row, in ");
        assertThat(audit.recent()).anyMatch(e -> e.action().equals("query") && e.toJson().contains("'Emm'"));

        // The switch is a value too.
        Fx.run(() -> {
            ((DTextField) running.control("title").orElseThrow()).setText("");
            ((DToggleSwitch) running.control("inStock").orElseThrow()).setSelected(true);
            find.fire();
        });
        Fx.await(() -> !running.isRunning() && !running.status().startsWith("Running"));
        assertThat(Fx.on(() -> results.getItems().size())).isBetween(1, 20);

        Fx.run(() -> ((Button) running.control("clear").orElseThrow()).fire());
        assertThat(Fx.on(() -> results.getItems().size())).isZero();
        assertThat(Fx.on(() -> running.valueOf("inStock"))).isEqualTo("false");
    }

    @Test
    void aFieldsCheckStopsARunUntilWhatsTypedIsRight() throws Exception {
        BuilderView view = view();
        CartridgeView running = Fx.on(() -> {
            view.open(Examples.bookApi(), null);
            view.showTryIt();
            CartridgeView r = view.running().orElseThrow();
            ((DTextField) r.control("book").orElseThrow()).setText("two");
            ((Button) r.control("ask").orElseThrow()).fire();
            return r;
        });
        assertThat(Fx.on(running::isRunning)).isFalse();
        assertThat(audit.recent()).noneMatch(e -> e.action().equals("request"));
        assertThat(Fx.on(() -> ((TextArea) running.control("answer").orElseThrow()).getText())).isEmpty();
    }

    @Test
    void savesWhereItSaysAndAsksBeforeThrowingChangesAway() throws Exception {
        BuilderView view = view();
        Path saved = Fx.on(() -> {
            view.draft().setCartridge("name", "My Finder");
            assertThat(view.draft().isChanged()).isTrue();
            return view.save().orElseThrow();
        });
        assertThat(saved).isEqualTo(store().fileFor(Examples.bookFinder()));
        assertThat(DesignFile.read(saved).name()).isEqualTo("My Finder");
        assertThat(Fx.on(() -> view.draft().isChanged())).isFalse();
        assertThat(Fx.on(view::savedText)).isEqualTo("Saved");

        Fx.run(() -> {
            view.draft().setCartridge("name", "Changed again");
            view.confirmWith((owner, question) -> false);
            view.newDesign();
            assertThat(view.draft().design().name()).isEqualTo("Changed again");
            view.confirmWith((owner, question) -> question.contains("aren't saved"));
            view.newDesign();
            assertThat(view.draft().design().widgets()).isEmpty();
        });
        try (var files = Files.list(store().folder())) {
            assertThat(files).hasSize(1);
        }
    }
}
