package com.dframework.tracker.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.audit.AuditLog;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.kb.fx.FxHelpWindow;
import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Help;
import com.dframework.tracker.Pages;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerDeck;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.page.CallPage;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.page.Row;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tracker Three's JavaFX Cartridges: found, logged in to, and used. */
class FxTrackerCartridgeTest {

    @TempDir
    Path folder;

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/tracker-fx-" + UUID.randomUUID());
    private final FxPluginHost host = new FxPluginHost(AuditLog.inMemory(), settings);
    private Tracker tracker;

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    @BeforeEach
    void open() throws Exception {
        tracker = SampleTracker.open(folder);
    }

    @AfterEach
    void forget() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        tracker.closing();
        SampleTracker.forget(folder);
        settings.removeNode();
    }

    @Test
    void everyScreenIsACartridgeInTrackerThreesOwnCategory() {
        List<FxPlugin> found = FxPluginHost.discover().stream().filter(p -> p instanceof FxTrackerCartridge).toList();
        assertThat(found).extracting(FxPlugin::id)
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(Screen.values()).map(Screen::pluginId).toList());
        for (FxPlugin plugin : found) {
            assertThat(plugin.name()).isEqualTo(((FxTrackerCartridge) plugin).screen().title());
            assertThat(plugin.category()).isEqualTo("Tracker Three");
        }
    }

    @Test
    void aScreenAsksForTheLoginFirstThenShowsItself() throws Exception {
        FxTrackerCartridge myCalls = new FxMyCalls();
        FxPageView first = onFx(() -> {
            FxPluginPane pane = host.mount(myCalls);
            pane.start();
            return myCalls.page();
        });
        assertThat(first.page()).isInstanceOf(LoginPage.class);

        SampleTracker.login(tracker, "alex");
        FxPageView after = waitFor(() -> myCalls.page().page() instanceof LoginPage ? null : myCalls.page());
        assertThat(after.page().title()).isEqualTo("My Calls");
        assertThat(onFx(() -> after.table("calls").getItems().size())).isPositive();
    }

    @Test
    void everyScreenOpensForASuperUserWithoutAProblem() throws Exception {
        Session alex = SampleTracker.login(tracker, "alex");
        for (Screen screen : Screen.values()) {
            FxPageView view = onFx(() -> {
                FxPageView page = new FxPageView(Pages.create(screen, tracker, alex), outcome -> { });
                Scene scene = new Scene(new StackPane(page), 830, 500);
                page.start();
                scene.getRoot().applyCss();
                scene.getRoot().layout();
                return page;
            });
            assertThat(view.message()).as(screen.title()).doesNotContain("Something went wrong");
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void logsACallTypedIntoTheScreen() throws Exception {
        Session jordan = SampleTracker.login(tracker, "jordan");
        FxPageView view = onFx(() -> {
            FxPageView page = new FxPageView(Pages.create(Screen.LOG_CALL, tracker, jordan), outcome -> { });
            page.start();
            ComboBox<Choice> category = (ComboBox<Choice>) page.field(CallPage.CATEGORY);
            category.setValue(category.getItems().get(1));
            ((TextArea) page.field(CallPage.DESCRIPTION)).setText("Till printer offline after the update.");
            page.run("log");
            return page;
        });
        assertThat(view.message()).startsWith("Logged call 13.");
        assertThat(onFx(() -> ((TextField) view.field(CallPage.REF)).getText())).isEqualTo("13");
    }

    @Test
    void openingACallFromMyCallsShowsItInOpenCall() throws Exception {
        SampleTracker.login(tracker, "alex");
        FxTrackerCartridge openCall = new FxOpenCall();
        FxTrackerCartridge myCalls = new FxMyCalls();
        onFx(() -> {
            for (FxPluginPane pane : host.addToOutlookBar(new DOutlookBar(), List.of(openCall, myCalls),
                    FxPluginPane::start)) {
                pane.start();
            }
            return null;
        });
        FxPageView calls = waitFor(() -> myCalls.page().page() instanceof LoginPage ? null : myCalls.page());
        waitFor(() -> openCall.page().page() instanceof LoginPage ? null : openCall.page());
        int opened = onFx(() -> {
            Row first = calls.table("calls").getItems().get(0);
            calls.table("calls").getSelectionModel().select(first);
            calls.run("open");
            return first.id();
        });
        assertThat(onFx(() -> ((TextField) openCall.page().field(CallPage.REF)).getText()))
                .isEqualTo(String.valueOf(opened));
    }

    @Test
    void aReportIsMadeFromTheSampleData() throws Exception {
        Session alex = SampleTracker.login(tracker, "alex");
        AtomicReference<Outcome> made = new AtomicReference<>();
        onFx(() -> {
            FxPageView page = new FxPageView(Pages.create(Screen.TIME_SHEET_REPORT, tracker, alex), made::set);
            page.start();
            page.run("show");
            return null;
        });
        assertThat(made.get()).isNotNull();
        assertThat(made.get().report().getPages()).isNotEmpty();
    }

    @Test
    void theExportIsInTheAdminGroupForThoseWhoHaveIt() throws Exception {
        Session worker = SampleTracker.login(tracker, "tom");
        Session nothingElse = new Session(worker.accessControlId(), worker.employeeId(), "tom", "Tom", "Login only", Set.of(AccessFlag.LOGIN));
        for (Session session : List.of(worker, nothingElse)) {
            onFx(() -> {
                FxApplet applet = new FxApplet(TrackerDeck.forSession(TrackerDeck.read(null), session), FxPluginHost::discover,
                        AuditLog.inMemory(), settings);
                TrackerThreeFxApp.fillExport(applet, session, TrackerThreeFxApp.export(TrackerDeck.read(null)));
                TrackerThreeFxApp.fillHelp(applet);
                List<String> exports = applet.bar().getGroups().stream().filter(group -> group.getTitle().equals("Admin"))
                        .flatMap(group -> group.getItems().stream()).map(DOutlookBar.Item::getText)
                        .filter(text -> text.startsWith("Export")).toList();
                assertThat(exports).isEqualTo(session == worker ? List.of("Export Tracker Three") : List.of());
                assertThat(applet.bar().getGroups().getLast().getTitle()).isEqualTo("Help");
                applet.stage().hide();
                applet.dispose();
                return null;
            });
        }
    }

    @Test
    void everyoneHasTheHelpWhateverTheirAccessLevel() throws Exception {
        Session worker = SampleTracker.login(tracker, "tom");
        assertThat(worker.template()).isEqualTo("Worker");   // the lowest that can log in
        Session nothingElse = new Session(worker.accessControlId(), worker.employeeId(), "tom", "Tom", "Login only", Set.of(AccessFlag.LOGIN));
        for (Session session : List.of(worker, nothingElse)) {
            onFx(() -> {
                FxApplet applet = new FxApplet(TrackerDeck.forSession(TrackerDeck.read(null), session), FxPluginHost::discover,
                        AuditLog.inMemory(), settings);
                TrackerThreeFxApp.fillHelp(applet);
                applet.stage().show();
                DOutlookBar.Group help = applet.bar().getGroups().getLast();
                assertThat(help.getTitle()).isEqualTo("Help");
                assertThat(help.getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Tracker Three Help", "About Tracker Three");
                applet.bar().setSelectedItem(help.getItems().get(0));
                assertThat(FxHelpWindow.of(applet.stage(), Help.DECK).isShowing()).isTrue();
                applet.stage().hide();
                applet.dispose();
                return null;
            });
        }
    }

    @Test
    void theLogoIsImage7Synthetics() {
        assertThat(FxBranding.logo().getWidth()).isGreaterThan(100);
        assertThat(TrackerThreeFxApp.deck(List.of("--applet", "my-deck.json"))).isEqualTo(Path.of("my-deck.json"));
        assertThat(TrackerThreeFxApp.deck(List.of())).isNull();
    }

    private static <T> T waitFor(Callable<T> found) throws Exception {
        for (int i = 0; i < 100; i++) {
            T value = onFx(found);
            if (value != null) {
                return value;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("never came");
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);
    }
}
