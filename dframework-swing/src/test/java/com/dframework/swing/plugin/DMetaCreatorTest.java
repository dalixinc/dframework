package com.dframework.swing.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.prefs.Preferences;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.applet.AppletCheck;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletDraft;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.IconColour;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.nav.DOutlookBar;

/** Opening Disk Doctor in the Meta Creator, changing it, checking it and saving it, as someone would. */
class DMetaCreatorTest {

    private static final Path DISK_DOCTOR = Path.of("..", "applets", "disk-doctor.json");

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/creator-" + UUID.randomUUID());

    @TempDir
    Path folder;

    @AfterEach
    void cleanUp() throws Exception {
        settings.removeNode();
    }

    private static void onUi(ThrowingRunnable work) throws Exception {
        Exception[] failed = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                work.run();
            } catch (Exception e) {
                failed[0] = e;
            }
        });
        if (failed[0] != null) {
            throw failed[0];
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    /** Stands in for OS Commander: the settings Disk Doctor gives it. */
    private static final class Commander implements DPlugin {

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
        public JComponent createView(PluginContext context) {
            return new JLabel("a view");
        }
    }

    /** Stands in for App Manager, which describes no settings. */
    private static final class Apps implements DPlugin {

        @Override
        public String id() {
            return "com.dframework.apps";
        }

        @Override
        public String name() {
            return "App Manager";
        }

        @Override
        public JComponent createView(PluginContext context) {
            return new JLabel("a view");
        }
    }

    private DMetaCreator creator() {
        DOutlookBar bar = new DOutlookBar();
        DPluginHost host = new DPluginHost(AuditLog.inMemory(), settings);
        host.addInstalled(bar, skipped -> List.of(new Apps(), new Commander()), pane -> { });
        DMetaCreator creator = new DMetaCreator(host);
        JRootPane window = new JRootPane();   // for its toasts
        JPanel content = new JPanel();
        content.add(creator);
        window.setContentPane(content);
        return creator;
    }

    private static void type(JComponent field, String text) {
        ((DTextField) field).setText(text);
    }

    @Test
    void opensDiskDoctorWithEverythingInIt() throws Exception {
        onUi(() -> {
            DMetaCreator creator = creator();
            assertThat(creator.open(DISK_DOCTOR)).isTrue();
            AppletDraft draft = creator.draft();
            assertThat(draft.groups()).extracting(AppletDraft.Group::title).containsExactly("Examine", "Tools");
            assertThat(creator.tree().getRowCount()).as("both groups open, with their plugins").isEqualTo(5);
            assertThat(((DTextField) creator.field("Name")).getText()).isEqualTo("Disk Doctor");

            AppletDraft.Item disks = draft.items().get(0);
            creator.select(disks);
            assertThat(((DTextField) creator.field("On the bar")).getText()).isEqualTo("Disks");
            assertThat(((JComboBox<?>) creator.field("Icon colour")).getSelectedItem()).isEqualTo("Amber");
            assertThat(((DTextField) creator.field("allow")).getText()).isEqualTo("Disks");
            assertThat(((JComboBox<?>) creator.field("safety.level")).getSelectedItem()).isEqualTo("Look only");
            assertThat(((JCheckBox) creator.field("safety.level fixed")).isSelected()).isTrue();
            assertThat(((JCheckBox) creator.field("limit.lines fixed")).isEnabled()).as("nothing to fix").isFalse();
            assertThat(draft.items().get(1).colour()).isEqualTo(IconColour.EMERALD);
            assertThat(creator.check()).as("both plugins are installed, and Disk Doctor is right").isEmpty();
        });
    }

    @Test
    void changesSavesAndReadsBack() throws Exception {
        Path copy = folder.resolve("my-doctor.json");
        onUi(() -> {
            DMetaCreator creator = creator();
            creator.open(DISK_DOCTOR);
            creator.select(creator.draft().items().get(0));
            type(creator.field("limit.seconds"), "120");
            type(creator.field("On the bar"), "Drives");
            ((JComboBox<?>) creator.field("Icon colour")).setSelectedItem("Ruby");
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
            DMetaCreator creator = creator();
            creator.open(DISK_DOCTOR);
            type(creator.field("Name"), "");
            creator.select(creator.draft().items().get(0));
            type(creator.field("limit.seconds"), "a lot");

            assertThat(creator.saveTo(file)).isFalse();
            assertThat(creator.tabsForTest().getSelectedIndex()).as("the Problems tab").isEqualTo(1);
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
            DMetaCreator creator = creator();
            type(creator.field("Name"), "Two Commanders");
            creator.select(creator.draft().groups().get(0));
            type(creator.field("Title"), "Look");
            creator.toAdd().setSelectedIndex(1);   // OS Commander, after App Manager
            creator.buttons().get("Add").doClick();
            type(creator.field("On the bar"), "Disks");
            type(creator.field("allow"), "Disks, Logs");
            creator.buttons().get("Add again").doClick();
            type(creator.field("On the bar"), "Logs");
            type(creator.field("allow"), "Logs");
            assertThat(creator.draft().items().get(1).with()).as("follows the new name").isEqualTo("logs");
            ((JComboBox<?>) creator.field("safety.level")).setSelectedItem("Look only");
            ((JCheckBox) creator.field("safety.level fixed")).doClick();
            creator.buttons().get("Add group").doClick();
            creator.toAdd().setSelectedIndex(0);
            creator.buttons().get("Add").doClick();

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
            DMetaCreator creator = creator();
            creator.open(DISK_DOCTOR);
            AppletDraft draft = creator.draft();
            AppletDraft.Item logs = draft.items().get(1);
            creator.select(logs);
            creator.buttons().get("Up").doClick();
            assertThat(draft.groups().get(0).items().get(0)).isSameAs(logs);
            ((JComboBox<?>) creator.field("In the group")).setSelectedItem("Tools");
            assertThat(draft.groupOf(logs).title()).isEqualTo("Tools");
            creator.buttons().get("Remove").doClick();
            assertThat(draft.items()).doesNotContain(logs);
            assertThat(creator.preview()).doesNotContain("\"as\": \"Logs\"");
        });
    }
}
