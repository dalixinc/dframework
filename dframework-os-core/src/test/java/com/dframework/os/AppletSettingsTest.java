package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.applet.ConfiguredPreferences;
import com.dframework.core.applet.PluginConfig;
import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.Plugin;
import com.dframework.core.plugin.PluginServices;
import com.dframework.os.OsSettings.Setting;

/** OS Commander inside an applet, whose file says what it offers and how it starts. */
class AppletSettingsTest {

    private final Preferences node = Preferences.userRoot().node("com/dframework/test/os-applet-" + UUID.randomUUID());

    @TempDir
    Path folder;

    @AfterEach
    void cleanUp() throws Exception {
        node.removeNode();
    }

    /** As the plugins do it. */
    private static Optional<String> problem(String name, Object value) {
        return OsSettings.described().stream().filter(setting -> setting.name().equals(name)).findFirst()
                .map(setting -> setting.problem(value)).orElse(Optional.of("no setting called that"));
    }

    private OsSettings settings(Map<String, Object> values, String... fixed) {
        PluginConfig config = new PluginConfig(values, Set.of(fixed));
        values.forEach((name, value) -> assertThat(problem(name, value)).as(name).isEmpty());
        return new OsSettings(new PluginServices() {

            @Override
            public Plugin plugin() {
                throw new UnsupportedOperationException();
            }

            @Override
            public AuditLog auditLog() {
                throw new UnsupportedOperationException();
            }

            @Override
            public Preferences preferences() {
                return new ConfiguredPreferences(node, config);
            }

            @Override
            public Optional<PluginConfig.Value> configured(String setting) {
                return config.value(setting);
            }

            @Override
            public void addCommand(String category, String name, Runnable action) {
                throw new UnsupportedOperationException();
            }
        });
    }

    @Test
    void offersOnlyWhatsAllowed() {
        OsSettings disks = settings(Map.of("allow", List.of("Disks", "linux.logs.errors")));
        OperationLibrary library = OperationLibrary.load(folder, disks);
        assertThat(library.problems()).filteredOn(problem -> !problem.contains("linux.logs.errors")).isEmpty();
        assertThat(library.operations()).isNotEmpty()
                .allMatch(operation -> operation.category().equals("Disks") || operation.id().equals("linux.logs.errors"));
        assertThat(library.find("linux.processes.memory")).as("as if it didn't exist").isEmpty();
        assertThat(OperationLibrary.load(folder, settings(Map.of())).find("linux.processes.memory")).isPresent();
    }

    @Test
    void saysWhenSomethingAllowedDoesntExist() {
        OperationLibrary library = OperationLibrary.load(folder, settings(Map.of("allow", List.of("Disks", "Lgos"))));
        assertThat(library.problems()).singleElement().asString().contains("\"lgos\", which isn't a category");
    }

    @Test
    void theUsersOwnAreHeldToItToo() throws Exception {
        Files.writeString(folder.resolve("mine.json"), """
                {"format": 1, "category": "Mine", "os": ["linux"], "operations": [
                  {"id": "mine.one", "title": "T", "plain": "P", "risk": "read-only", "command": ["true"]}]}""");
        assertThat(OperationLibrary.load(folder, settings(Map.of("allow", List.of("Disks")))).find("mine.one")).isEmpty();
        assertThat(OperationLibrary.load(folder, settings(Map.of("allow", List.of("Mine")))).find("mine.one")).isPresent();
    }

    @Test
    void startsWhereTheFileSaysAndKeepsWhatsFixed() {
        OsSettings settings = settings(Map.of("limit.seconds", 60L, "safety.level", "look", "safety.never", List.of("Users")), "safety.level");
        assertThat(settings.get(Setting.SECONDS)).isEqualTo(60);
        assertThat(settings.isFixed(Setting.SECONDS)).isFalse();
        assertThat(settings.set(Setting.SECONDS, "90")).isTrue();
        assertThat(settings.get(Setting.SECONDS)).isEqualTo(90);
        assertThat(settings.never()).containsExactly("users");

        assertThat(settings.isLevelFixed()).isTrue();
        settings.setLevel(Safety.Level.ASK);
        assertThat(settings.level()).isEqualTo(Safety.Level.LOOK);
        settings.reset();
        assertThat(settings.get(Setting.SECONDS)).as("back to the file's").isEqualTo(60);
    }

    @Test
    void saysWhatsWrongWithASetting() {
        assertThat(problem("limit.second", 60L)).get().asString().contains("no setting called that");
        assertThat(problem("limit.seconds", 1L)).isPresent();
        assertThat(problem("limit.seconds", "60")).isPresent();
        assertThat(problem("safety.level", "everything")).get().asString().contains("look or ask");
        assertThat(problem("allow", List.of())).isPresent();
        assertThat(problem("safety.never", "Users")).isPresent();
    }
}
