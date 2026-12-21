package com.dframework.swing.util;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.ImageIcon;

import com.dframework.core.DFramework;
import com.dframework.core.Messages;

/**
 * Classpath-based access to DFramework's bundled icons and localised text.
 *
 * <p>Everything is loaded from the classpath rather than the working directory,
 * so it works the same from an IDE, a jar or a jlink image.
 */
public final class DResources {

    private static final String ICON_ROOT = "/com/dframework/swing/icons/";

    private static final Map<String, ImageIcon> CACHE = new ConcurrentHashMap<>();

    private DResources() {
    }

    /**
     * Loads one of DFramework's own icons, e.g. {@code "app.gif"}.
     *
     * @param name file name within the DFramework icon folder
     * @return the icon, or empty if no such resource exists
     */
    public static Optional<ImageIcon> icon(String name) {
        return icon(DResources.class, ICON_ROOT + name);
    }

    /**
     * Loads an icon relative to {@code anchor}, using the same rules as
     * {@link Class#getResource(String)}. Results are cached.
     *
     * @param anchor class whose loader and package resolve the path
     * @param path   resource path; a leading {@code /} makes it absolute
     * @return the icon, or empty if no such resource exists
     */
    public static Optional<ImageIcon> icon(Class<?> anchor, String path) {
        URL url = anchor.getResource(path);
        if (url == null) {
            return Optional.empty();
        }
        return Optional.of(CACHE.computeIfAbsent(url.toExternalForm(), k -> new ImageIcon(url)));
    }

    /**
     * Loads an icon from a classpath resource or, failing that, a file path,
     * e.g. {@code "com/myapp/logo.png"} or {@code "./icons/alien10.gif"}.
     *
     * @param location classpath resource (leading {@code /} optional) or file path
     * @return the icon, or empty if neither exists
     */
    public static Optional<ImageIcon> load(String location) {
        String resource = location.startsWith("/") ? location.substring(1) : location;
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        URL url = loader != null ? loader.getResource(resource) : null;
        if (url == null) {
            url = DResources.class.getClassLoader().getResource(resource);
        }
        if (url == null) {
            return fromFile(location);
        }
        URL found = url;
        return Optional.of(CACHE.computeIfAbsent(found.toExternalForm(), k -> new ImageIcon(found)));
    }

    /**
     * An icon from a file, read into memory first. Given the file itself,
     * Java's image loader reads it on a thread of its own and lets go of it a
     * little later, and on Windows a file that's open can't be deleted or
     * replaced.
     */
    private static Optional<ImageIcon> fromFile(String location) {
        URL url = fileUrl(location);
        if (url == null) {
            return Optional.empty();
        }
        try {
            byte[] bytes = Files.readAllBytes(Path.of(location));
            return Optional.of(CACHE.computeIfAbsent(url.toExternalForm(), k -> new ImageIcon(bytes)));
        } catch (IOException | InvalidPathException e) {
            return Optional.empty();
        }
    }

    private static URL fileUrl(String location) {
        try {
            Path path = Path.of(location);
            return Files.isRegularFile(path) ? path.toUri().toURL() : null;
        } catch (InvalidPathException | MalformedURLException e) {
            return null;
        }
    }

    /** The default DFramework application icon. */
    public static ImageIcon appIcon() {
        return CACHE.computeIfAbsent("app", k -> new ImageIcon(DFramework.appIcon()));
    }

    /**
     * Looks up a localised message from DFramework's resource bundle.
     * The bundle lives in DFramework core; this is {@link Messages#message(String)}.
     *
     * @param key message key
     * @return the message for the default locale
     */
    public static String message(String key) {
        return Messages.message(key);
    }
}
