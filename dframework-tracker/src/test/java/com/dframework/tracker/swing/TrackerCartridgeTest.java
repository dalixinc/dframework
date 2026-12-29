package com.dframework.tracker.swing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.dframework.core.audit.AuditLog;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Help;
import com.dframework.tracker.Pages;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerDeck;
import com.dframework.tracker.page.CallPage;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.page.Outcome;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tracker Three's Swing Cartridges: found, logged in to, and used. */
class TrackerCartridgeTest {

    @TempDir
    Path folder;

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/tracker-" + UUID.randomUUID());
    private final DPluginHost host = new DPluginHost(AuditLog.inMemory(), settings);
    private Tracker tracker;

    @BeforeEach
    void open() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        tracker = SampleTracker.open(folder);
    }

    @AfterEach
    void forget() throws Exception {
        if (tracker != null) {
            onEdt(() -> {
                host.disposeAll();
                return null;
            });
            tracker.closing();
            SampleTracker.forget(folder);
        }
        settings.removeNode();
    }

    @Test
    void everyScreenIsACartridgeInTrackerThreesOwnCategory() {
        List<DPlugin> found = DPluginHost.discover().stream().filter(p -> p instanceof TrackerCartridge).toList();
        assertThat(found).extracting(DPlugin::id)
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(Screen.values()).map(Screen::pluginId).toList());
        for (DPlugin plugin : found) {
            Screen screen = ((TrackerCartridge) plugin).screen();
            assertThat(plugin.name()).isEqualTo(screen.title());
            assertThat(plugin.category()).isEqualTo("Tracker Three");
            assertThat(plugin.description()).contains("Tracker Three");
        }
    }

    @Test
    void aScreenAsksForTheLoginFirstThenShowsItself() throws Exception {
        TrackerCartridge myCalls = new MyCalls();
        PageView first = onEdt(() -> {
            mount(myCalls);
            return myCalls.page();
        });
        assertThat(first.page()).isInstanceOf(LoginPage.class);

        SampleTracker.login(tracker, "alex");
        PageView after = waitFor(() -> myCalls.page().page() instanceof LoginPage ? null : myCalls.page());
        assertThat(after.page().title()).isEqualTo("My Calls");
        assertThat(after.table("calls").getRowCount()).isPositive();
    }

    @Test
    void everyScreenOpensForASuperUserWithoutAProblem() throws Exception {
        Session alex = SampleTracker.login(tracker, "alex");
        for (Screen screen : Screen.values()) {
            PageView view = onEdt(() -> {
                PageView page = new PageView(Pages.create(screen, tracker, alex), outcome -> { });
                page.setSize(830, 500);
                page.start();
                page.doLayout();
                return page;
            });
            assertThat(view.message()).as(screen.title()).doesNotContain("Something went wrong");
            assertThat(view.page().title()).as(screen.title()).isNotBlank();
        }
    }

    @Test
    void logsACallTypedIntoTheScreen() throws Exception {
        Session jordan = SampleTracker.login(tracker, "jordan");
        PageView view = onEdt(() -> {
            PageView page = new PageView(Pages.create(Screen.LOG_CALL, tracker, jordan), outcome -> { });
            page.start();
            JComboBox<?> category = (JComboBox<?>) page.field(CallPage.CATEGORY);
            category.setSelectedIndex(1);
            ((JTextArea) page.field(CallPage.DESCRIPTION)).setText("Till printer offline after the update.");
            page.run("log");
            return page;
        });
        assertThat(view.message()).startsWith("Logged call 13.");
        assertThat(((JTextField) view.field(CallPage.REF)).getText()).isEqualTo("13");
        assertThat(tracker.store().call(13).orElseThrow().description()).isEqualTo("Till printer offline after the update.");
    }

    @Test
    void openingACallFromMyCallsShowsItInOpenCall() throws Exception {
        SampleTracker.login(tracker, "alex");
        TrackerCartridge openCall = new OpenCall();
        TrackerCartridge myCalls = new MyCalls();
        // On an Outlook bar, as in the App Deck: another Cartridge can only bring forward what's on the bar.
        onEdt(() -> {
            for (DPluginPane pane : host.addToOutlookBar(new com.dframework.swing.nav.DOutlookBar(),
                    List.of(openCall, myCalls), DPluginPane::start)) {
                pane.setSize(830, 500);
                pane.start();
            }
            return null;
        });
        PageView calls = waitFor(() -> myCalls.page().page() instanceof LoginPage ? null : myCalls.page());
        waitFor(() -> openCall.page().page() instanceof LoginPage ? null : openCall.page());
        String opened = onEdt(() -> {
            JTable table = calls.table("calls");
            table.setRowSelectionInterval(0, 0);
            String ref = String.valueOf(table.getValueAt(0, 0));
            calls.run("open");
            return ref;
        });
        PageView call = openCall.page();
        String shown = onEdt(() -> ((JTextField) call.field(CallPage.REF)).getText());
        assertThat(shown).isEqualTo(opened);
    }

    @Test
    void aReportIsMadeFromTheSampleData() throws Exception {
        Session alex = SampleTracker.login(tracker, "alex");
        AtomicReference<Outcome> made = new AtomicReference<>();
        onEdt(() -> {
            PageView page = new PageView(Pages.create(Screen.CALL_SUMMARY_REPORT, tracker, alex), made::set);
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
            onEdt(() -> {
                DApplet applet = new DApplet(TrackerDeck.forSession(TrackerDeck.read(null), session), DPluginHost::discover,
                        AuditLog.inMemory(), settings);
                TrackerThreeApp.fillExport(applet, session, TrackerThreeApp.export(TrackerDeck.read(null)));
                TrackerThreeApp.fillHelp(applet);
                List<String> exports = applet.bar().getGroups().stream().filter(group -> group.getTitle().equals("Admin"))
                        .flatMap(group -> group.getItems().stream()).map(DOutlookBar.Item::getText)
                        .filter(text -> text.startsWith("Export")).toList();
                assertThat(exports).isEqualTo(session == worker ? List.of("Export Tracker Three") : List.of());
                assertThat(applet.bar().getGroups().getLast().getTitle()).isEqualTo("Help");
                applet.frame().dispose();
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
            onEdt(() -> {
                DApplet applet = new DApplet(TrackerDeck.forSession(TrackerDeck.read(null), session), DPluginHost::discover,
                        AuditLog.inMemory(), settings);
                TrackerThreeApp.fillHelp(applet);
                DOutlookBar.Group help = applet.bar().getGroups().getLast();
                assertThat(help.getTitle()).isEqualTo("Help");
                assertThat(help.getItems()).extracting(DOutlookBar.Item::getText).containsExactly("Tracker Three Help", "About Tracker Three");
                HelpWindow window = HelpWindow.of(applet.frame(), Help.DECK);
                window.setFocusableWindowState(false);   // other modules' tests, at the same time, may need the keyboard
                applet.bar().setSelectedItem(help.getItems().get(0));
                assertThat(window.isVisible()).isTrue();
                applet.frame().dispose();
                applet.dispose();
                return null;
            });
        }
    }

    @Test
    void theHelpOpensFromTheLoginWithoutLosingWhatsTyped() throws Exception {
        onEdt(() -> {
            JDialog login = TrackerThreeApp.loginWindow();
            PageView view = new PageView(new LoginPage(tracker, session -> { }), outcome -> { });
            login.setContentPane(view);
            HelpWindow.openWithF1(login, Help.DECK);
            view.start();
            ((javax.swing.text.JTextComponent) view.field("name")).setText("prudence");
            HelpWindow help = HelpWindow.of(login, Help.DECK);
            help.setFocusableWindowState(false);
            // A window that isn't shown gets no keys. DeckExportTest presses F1 on a login that is.
            login.getRootPane().getActionForKeyStroke(javax.swing.KeyStroke.getKeyStroke("F1")).actionPerformed(null);
            assertThat(help.isVisible()).isTrue();
            assertThat(help.getOwner()).isSameAs(login);
            assertThat(tracker.session()).isEmpty();
            help.setVisible(false);
            assertThat(((javax.swing.text.JTextComponent) view.field("name")).getText()).isEqualTo("prudence");
            login.dispose();
            return null;
        });
    }

    @Test
    void theLoginHasItsOwnTaskbarButtonAndOpensInFront() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JDialog login = TrackerThreeApp.loginWindow();
            try {
                assertThat(login.getOwner()).isNull();   // an owned window gets no taskbar button on Windows
                assertThat(login.isAlwaysOnTop()).isTrue();
                assertThat(login.isModal()).isTrue();
            } finally {
                login.dispose();
            }
        });
    }

    @Test
    void theSplashAndAboutShowTheImage7SyntheticsLogo() throws Exception {
        assertThat(Branding.logo().getWidth()).isGreaterThan(100);
        String about = onEdt(() -> {
            List<String> texts = new ArrayList<>();
            collect(Branding.about(), texts);
            return String.join("\n", texts);
        });
        assertThat(about).contains("Built by Image 7 Synthetics").doesNotContainIgnoringCase("independent");
        String splash = onEdt(() -> {
            javax.swing.JWindow window = Branding.splash();
            List<String> texts = new ArrayList<>();
            collect(window.getContentPane(), texts);
            window.dispose();
            return String.join("\n", texts);
        });
        assertThat(splash).contains("Tracker Three").contains("Built by Image 7 Synthetics");
    }

    private DPluginPane mount(DPlugin plugin) {
        DPluginPane pane = host.mount(plugin);
        pane.setSize(830, 500);
        pane.start();
        return pane;
    }

    private static void collect(java.awt.Component component, List<String> texts) {
        if (component instanceof javax.swing.JLabel label && label.getText() != null) {
            texts.add(label.getText());
        }
        if (component instanceof javax.swing.text.JTextComponent text) {
            texts.add(text.getText());
        }
        if (component instanceof java.awt.Container container) {
            for (java.awt.Component child : container.getComponents()) {
                collect(child, texts);
            }
        }
    }

    private static <T> T waitFor(Callable<T> found) throws Exception {
        for (int i = 0; i < 100; i++) {
            T value = onEdt(found);
            if (value != null) {
                return value;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("never came");
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        return result.get();
    }

    @SuppressWarnings("unused")
    private static Map<String, String> none() {
        return Map.of();
    }
}
