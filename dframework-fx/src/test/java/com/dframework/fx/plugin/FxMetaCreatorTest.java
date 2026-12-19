package com.dframework.fx.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.prefs.Preferences;

import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.applet.AppletCheck;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletDraft;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.IconColour;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.fx.FxToolkit;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.nav.DOutlookBar;

/** Opening Disk Doctor in the JavaFX Meta Creator, changing it, checking it and saving it, as someone would. */
class FxMetaCreatorTest {

    private static final Path DISK_DOCTOR = Path.of("..", "applets", "disk-doctor.json");

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/creator-" + UUID.randomUUID());

    @TempDir
    Path folder;

    @AfterEach
    void cleanUp() throws Exception {
        settings.removeNode();
    }

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    private static void onUi(ThrowingRunnable work) throws Exception {
        FxToolkit.onFx(() -> {
            work.run();
            return null;
        });
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    /** Stands in for OS Commander: the settings Disk Doctor gives it. */
    private static final class Commander implements FxPlugin {

        @Override
        public String id() {
            return "com.dframework.os";
        }

        @Override
        public String name() {
            return "OS Commander";
        }

        @Override
        public List<PluginSetting> settings() {
            return List.of(PluginSetting.whole("limit.seconds", "Time limit", "Seconds.", 60, 1, 3600),
                    PluginSetting.whole("limit.lines", "Lines", "At most.", 2000, 10, 100_000),
                    PluginSetting.choice("safety.level", "Safety", "What it may do.", "ask", Map.of("look", "Look only", "ask", "Ask")),
                    PluginSetting.namesFromFile("allow", "Allow", "Which tabs."));
        }

        @Override
        public Node createView(FxPluginContext context) {
            return new Label("a view");
        }
    }

    /** Stands in for App Manager, which describes no settings. */
    private static final class Apps implements FxPlugin {

        @Override
        public String id() {
            return "com.dframework.apps";
        }

        @Override
        public String name() {
            return "App Manager";
        }

        @Override
        public Node createView(FxPluginContext context) {
            return new Label("a view");
        }
    }

    private FxMetaCreator creator() {
        DOutlookBar bar = new DOutlookBar();
        FxPluginHost host = new FxPluginHost(AuditLog.inMemory(), settings);
        host.addInstalled(bar, skipped -> List.of(new Apps(), new Commander()), pane -> { });
        return new FxMetaCreator(host);
    }

    @SuppressWarnings("unchecked")   // the lists of choices are all of text
    private static void choose(Node box, String choice) {
        ((ComboBox<String>) box).getSelectionModel().select(choice);
    }

    private static void type(Node field, String text) {
        ((DTextField) field).setText(text);
    }

    @Test
    void opensDiskDoctorWithEverythingInIt() throws Exception {
        onUi(() -> {
            FxMetaCreator creator = creator();
            assertThat(creator.open(DISK_DOCTOR)).isTrue();
            AppletDraft draft = creator.draft();
            assertThat(draft.groups()).extracting(AppletDraft.Group::title).containsExactly("Examine", "Tools");
            assertThat(creator.tree().getExpandedItemCount()).as("both groups open, with their plugins").isEqualTo(5);
            assertThat(((DTextField) creator.field("Name")).getText()).isEqualTo("Disk Doctor");

            AppletDraft.Item disks = draft.items().get(0);
            creator.select(disks);
            assertThat(((DTextField) creator.field("On the bar")).getText()).isEqualTo("Disks");
            assertThat(((ComboBox<?>) creator.field("Icon colour")).getSelectionModel().getSelectedItem()).isEqualTo("Amber");
            assertThat(((DTextField) creator.field("allow")).getText()).isEqualTo("Disks");
            assertThat(((ComboBox<?>) creator.field("safety.level")).getSelectionModel().getSelectedItem()).isEqualTo("Look only");
            assertThat(((CheckBox) creator.field("safety.level fixed")).isSelected()).isTrue();
            assertThat(((CheckBox) creator.field("limit.lines fixed")).isDisabled()).as("nothing to fix").isTrue();
            assertThat(draft.items().get(1).colour()).isEqualTo(IconColour.EMERALD);
            assertThat(creator.check()).as("both plugins are installed, and Disk Doctor is right").isEmpty();
        });
    }

    @Test
    void changesSavesAndReadsBack() throws Exception {
        Path copy = folder.resolve("my-doctor.json");
        onUi(() -> {
            FxMetaCreator creator = creator();
            creator.open(DISK_DOCTOR);
            creator.select(creator.draft().items().get(0));
            type(creator.field("limit.seconds"), "120");
            type(creator.field("On the bar"), "Drives");
            choose(creator.field("Icon colour"), "Ruby");
            assertThat(creator.preview()).contains("\"as\": \"Drives\"", "\"colour\": \"ruby\"", "\"limit.seconds\": 120");

            assertThat(creator.saveTo(copy)).isTrue();
            assertThat(creator.commands()).contains(":dframework-demo:run --args=\"--applet " + copy.toAbsolutePath(),
                    ":dframework-fx-demo:run");
        });
        AppletConfig saved = AppletReader.read(copy);
        AppletConfig.Item drives = saved.items().get(0);
        assertThat(drives.title()).isEqualTo("Drives");
        assertThat(drives.colour()).isEqualTo(IconColour.RUBY);
        assertThat(drives.settings().values()).containsEntry("limit.seconds", 120L).containsEntry("allow", List.of("Disks"));
        assertThat(drives.settings().fixed()).containsExactly("safety.level");
        AppletConfig original = AppletReader.read(DISK_DOCTOR);
        assertThat(saved.items().subList(1, 3)).as("the rest as it was").isEqualTo(original.items().subList(1, 3));
        assertThat(saved.swingTheme()).isEqualTo(original.swingTheme());
    }

    @Test
    void doesNotSaveWhileThereAreErrors() throws Exception {
        Path file = folder.resolve("broken.json");
        onUi(() -> {
            FxMetaCreator creator = creator();
            creator.open(DISK_DOCTOR);
            type(creator.field("Name"), "");
            creator.select(creator.draft().items().get(0));
            type(creator.field("limit.seconds"), "a lot");

            assertThat(creator.saveTo(file)).isFalse();
            assertThat(creator.tabsForTest().getSelectionModel().getSelectedIndex()).as("the Problems tab").isEqualTo(1);
            List<AppletCheck.Problem> problems = creator.check();
            assertThat(problems).extracting(AppletCheck.Problem::where).containsExactly("The applet", "\"Disks\" in Examine");
            assertThat(problems.get(1).message()).contains("whole number");
        });
        assertThat(Files.exists(file)).isFalse();
    }

    @Test
    void buildsANewAppletWithTheSamePluginTwice() throws Exception {
        Path file = folder.resolve("two-commanders.json");
        onUi(() -> {
            FxMetaCreator creator = creator();
            type(creator.field("Name"), "Two Commanders");
            creator.select(creator.draft().groups().get(0));
            type(creator.field("Title"), "Look");
            creator.toAdd().getSelectionModel().select(1);   // OS Commander, after App Manager
            creator.buttons().get("Add").fire();
            type(creator.field("On the bar"), "Disks");
            type(creator.field("allow"), "Disks, Logs");
            creator.buttons().get("Add again").fire();
            type(creator.field("On the bar"), "Logs");
            type(creator.field("allow"), "Logs");
            assertThat(creator.draft().items().get(1).with()).as("follows the new name").isEqualTo("logs");
            choose(creator.field("safety.level"), "Look only");
            ((CheckBox) creator.field("safety.level fixed")).fire();
            creator.buttons().get("Add group").fire();
            creator.toAdd().getSelectionModel().select(0);
            creator.buttons().get("Add").fire();

            assertThat(creator.saveTo(file)).as(creator.check().toString()).isTrue();
        });
        AppletConfig saved = AppletReader.read(file);
        assertThat(saved.name()).isEqualTo("Two Commanders");
        assertThat(saved.bar()).extracting(AppletConfig.Group::title).containsExactly("Look", "Group 2");
        assertThat(saved.items()).extracting(AppletConfig.Item::instance)
                .containsExactly("com.dframework.os#disks", "com.dframework.os#logs", "com.dframework.apps");
        assertThat(saved.items().get(0).settings().values()).containsEntry("allow", List.of("Disks", "Logs"));
        assertThat(saved.items().get(1).settings().values()).containsEntry("allow", List.of("Logs"))
                .containsEntry("safety.level", "look");
        assertThat(saved.items().get(1).settings().fixed()).containsExactly("safety.level");
    }

    @Test
    void groupsAndItemsMoveAndGo() throws Exception {
        onUi(() -> {
            FxMetaCreator creator = creator();
            creator.open(DISK_DOCTOR);
            AppletDraft draft = creator.draft();
            AppletDraft.Item logs = draft.items().get(1);
            creator.select(logs);
            creator.buttons().get("Up").fire();
            assertThat(draft.groups().get(0).items().get(0)).isSameAs(logs);
            choose(creator.field("In the group"), "Tools");
            assertThat(draft.groupOf(logs).title()).isEqualTo("Tools");
            creator.buttons().get("Remove").fire();
            assertThat(draft.items()).doesNotContain(logs);
            assertThat(creator.preview()).doesNotContain("\"as\": \"Logs\"");
        });
    }
}
