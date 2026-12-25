package com.dframework.core.plugin;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.List;
import java.util.Optional;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * What there is to know about an installed plugin, as it was when asked. A Plugin Manager shows these.
 *
 * @param id       its id, and the name of its saved settings
 * @param group    where it is on the Outlook bar
 * @param iconId   its icon, or {@code null}
 * @param version  from its jar, or empty if the jar doesn't say
 * @param file     the jar it came from, or the folder of classes while it's being developed; empty if that can't be told
 * @param state    whether it's on, and running
 * @param failure  why it couldn't start, or empty
 * @param settings the ones it says it has
 */
public record PluginInfo(String id, String name, String description, String group, String iconId, String version, String file,
        State state, String failure, List<PluginSetting> settings) {

    public PluginInfo {
        settings = List.copyOf(settings);
    }

    /** Whether a plugin is on, and how it's getting on. */
    public enum State {

        /** Turned off: not on the bar, and nothing of it is running. */
        OFF("Off"),
        /** On, but nobody has opened it yet, so it hasn't started. */
        READY("Ready"),
        RUNNING("Running"),
        FAILED("Couldn't start");

        private final String label;

        State(String label) {
            this.label = label;
        }

        /** What to call it on screen. */
        public String label() {
            return label;
        }
    }

    public boolean isOn() {
        return state != State.OFF;
    }

    /** The settings a person can change; the rest are for an applet's file. */
    public List<PluginSetting> changeable() {
        return settings.stream().filter(setting -> !setting.fileOnly()).toList();
    }

    /** The file {@code plugin} was made from ({@link Plugin#source()}), or else the jar or folder of classes it came from. */
    static Optional<Path> fileOf(Plugin plugin) {
        Optional<Path> made = plugin.source();
        if (made.isPresent()) {
            return made;
        }
        try {
            CodeSource source = plugin.getClass().getProtectionDomain().getCodeSource();
            return source == null || source.getLocation() == null ? Optional.empty()
                    : Optional.of(Path.of(source.getLocation().toURI()));
        } catch (URISyntaxException | RuntimeException notAFile) {
            return Optional.empty();
        }
    }

    /** The {@code Implementation-Version} in the jar's manifest, or empty. Read directly: a module doesn't offer it. */
    static String versionIn(Path file) {
        if (!Files.isRegularFile(file)) {
            return "";
        }
        try (JarFile jar = new JarFile(file.toFile())) {
            Manifest manifest = jar.getManifest();
            String version = manifest == null ? null : manifest.getMainAttributes().getValue("Implementation-Version");
            return version == null ? "" : version;
        } catch (IOException unreadable) {
            return "";
        }
    }
}
