package com.dframework.core.export;

import com.dframework.core.plugin.Plugin;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Which jar each Cartridge's screens are in, for one toolkit.
 *
 * <p>The plugins this program is running come first: each one's class says which jar it came from. A Cartridge for
 * the other toolkit (Swing Cartridges in the JavaFX demo) isn't running, so its jars' service files name its plugin
 * classes, and each is made, in a class loader of its own that's thrown away afterwards, only to ask its id.
 */
final class Cartridges {

    /** A Cartridge: its id, its name, and the unit its screens are in. */
    record Found(String id, String name, RuntimeJars.Unit unit) {
    }

    private Cartridges() {
    }

    /**
     * @param running the plugins this program has; those of {@code toolkit} are used as they are
     */
    static Map<String, Found> find(RuntimeJars jars, Toolkit toolkit, List<? extends Plugin> running) throws ExportException {
        Map<String, Found> found = new LinkedHashMap<>();
        for (Plugin plugin : running) {
            Optional<RuntimeJars.Unit> unit = fileOf(plugin.getClass()).flatMap(jars::unitAt);
            if (unit.isPresent() && provides(unit.get(), toolkit)) {
                found.putIfAbsent(plugin.id(), new Found(plugin.id(), plugin.name(), unit.get()));
            }
        }
        List<RuntimeJars.Unit> others = new ArrayList<>();
        for (RuntimeJars.Unit unit : jars.units()) {
            if (provides(unit, toolkit) && found.values().stream().noneMatch(f -> f.unit() == unit)) {
                others.add(unit);
            }
        }
        if (!others.isEmpty()) {
            askEach(jars, toolkit, others, found);
        }
        return found;
    }

    private static boolean provides(RuntimeJars.Unit unit, Toolkit toolkit) throws ExportException {
        try {
            return !RuntimeJars.providers(unit, toolkit.service()).isEmpty();
        } catch (IOException e) {
            throw new ExportException(unit.name() + " couldn't be read: " + e.getMessage(), e);
        }
    }

    /** Makes each provider in {@code units}, in a loader of its own, and asks its id and name. */
    private static void askEach(RuntimeJars jars, Toolkit toolkit, List<RuntimeJars.Unit> units, Map<String, Found> found)
            throws ExportException {
        List<URL> urls = new ArrayList<>();
        for (RuntimeJars.Unit unit : jars.units()) {
            for (Path path : unit.paths()) {
                try {
                    urls.add(path.toUri().toURL());
                } catch (MalformedURLException impossible) {
                    throw new IllegalStateException(impossible);
                }
            }
        }
        try (URLClassLoader loader = new URLClassLoader("dframework-export", urls.toArray(URL[]::new),
                ClassLoader.getPlatformClassLoader())) {
            for (RuntimeJars.Unit unit : units) {
                for (String provider : RuntimeJars.providers(unit, toolkit.service())) {
                    try {
                        Object plugin = loader.loadClass(provider).getConstructor().newInstance();
                        String id = (String) plugin.getClass().getMethod("id").invoke(plugin);
                        String name = (String) plugin.getClass().getMethod("name").invoke(plugin);
                        found.putIfAbsent(id, new Found(id, name, unit));
                    } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                        // One that can't even be made here can't be exported; the App Deck's check says which.
                        System.getLogger(Cartridges.class.getName())
                                .log(System.Logger.Level.WARNING, "Couldn't ask " + provider + " its id", e);
                    }
                }
            }
        } catch (IOException e) {
            throw new ExportException("The Cartridges' jars couldn't be read: " + e.getMessage(), e);
        }
    }

    /** The jar, or folder of classes, a class came from. */
    static Optional<Path> fileOf(Class<?> type) {
        try {
            CodeSource source = type.getProtectionDomain().getCodeSource();
            return source == null || source.getLocation() == null ? Optional.empty()
                    : Optional.of(Path.of(source.getLocation().toURI()));
        } catch (java.net.URISyntaxException | RuntimeException notAFile) {
            return Optional.empty();
        }
    }
}
