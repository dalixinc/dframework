package com.dframework.swing.util;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.plugin.Plugin;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;

/**
 * DFramework's icons ({@link DIcons}) as Swing {@link Icon}s. Each icon pairs
 * its size with the double-size file, so it stays sharp on HiDPI screens, and
 * flat icons come in the version that suits the current theme, light or dark.
 *
 * <pre>{@code
 * saveButton.setIcon(SwingIcons.small("save", 16).orElse(null));   // none under Classic
 * SwingIcons.onChange(() -> saveButton.setIcon(SwingIcons.small("save", 16).orElse(null)));
 * }</pre>
 */
public final class SwingIcons {

    private static final Map<URL, Image> IMAGES = new ConcurrentHashMap<>();

    private SwingIcons() {
    }

    /** The jewel {@code id} drawn at {@code size} pixels. */
    public static Optional<Icon> jewel(String id, int size) {
        return jewel(id, size, IconColour.DEFAULT);
    }

    /** {@link #jewel(String, int)} in {@code colour}, or in its home colour if it has no such version. */
    public static Optional<Icon> jewel(String id, int size, IconColour colour) {
        return DIcons.jewel(id, size, colour).map(base -> icon(base, DIcons.jewel(id, size * 2, colour), size));
    }

    /** The flat icon {@code id} at {@code size} pixels, light or dark to suit the current theme. */
    public static Optional<Icon> spectrum(String id, int size) {
        return spectrum(id, size, IconColour.DEFAULT);
    }

    /** {@link #spectrum(String, int)} in {@code colour}, or in its home colour if it has no such version. */
    public static Optional<Icon> spectrum(String id, int size, IconColour colour) {
        return spectrum(id, size, isDark(), colour);
    }

    /** The flat icon {@code id} for a dark background if {@code dark}, or else a light one, whatever the theme. */
    public static Optional<Icon> spectrum(String id, int size, boolean dark, IconColour colour) {
        return DIcons.spectrum(id, size, dark, colour)
                .map(base -> icon(base, DIcons.spectrum(id, size * 2, dark, colour), size));
    }

    /**
     * The large icon for {@code id} in the application's icon set: a jewel (or the
     * flat icon, if it has no jewel), a flat icon, or nothing under Classic.
     */
    public static Optional<Icon> large(String id, int size) {
        return large(id, size, IconColour.DEFAULT);
    }

    /** {@link #large(String, int)} in {@code colour}. */
    public static Optional<Icon> large(String id, int size, IconColour colour) {
        return switch (DIcons.iconSet()) {
            case JEWELS -> jewel(id, size, colour).or(() -> spectrum(id, size, colour));
            case SPECTRUM -> spectrum(id, size, colour);
            case CLASSIC -> Optional.empty();
        };
    }

    /** The flat icon for {@code id}, or nothing under Classic. For menus, buttons and the like. */
    public static Optional<Icon> small(String id, int size) {
        return small(id, size, IconColour.DEFAULT);
    }

    /** {@link #small(String, int)} in {@code colour}. */
    public static Optional<Icon> small(String id, int size, IconColour colour) {
        return DIcons.iconSet() == IconSet.CLASSIC ? Optional.empty() : spectrum(id, size, colour);
    }

    /**
     * A plugin's picture at {@code size} pixels: from its {@link Plugin#iconId() icon id}
     * in the application's icon set, or else {@code classic}.
     */
    public static Icon forPlugin(Plugin plugin, int size, Icon classic) {
        return forPlugin(plugin, size, classic, IconColour.DEFAULT);
    }

    /** {@link #forPlugin(Plugin, int, Icon)} in {@code colour}. {@code classic} has only its own colours. */
    public static Icon forPlugin(Plugin plugin, int size, Icon classic, IconColour colour) {
        String id = plugin.iconId();
        return id == null ? classic : large(id, size, colour).orElse(classic);
    }

    /**
     * Calls {@code refresh} on the Swing thread whenever the icon set or the
     * theme changes, so icons can be set again. It is not called now.
     */
    public static void onChange(Runnable refresh) {
        Runnable onEdt = () -> {
            if (SwingUtilities.isEventDispatchThread()) {
                refresh.run();
            } else {
                SwingUtilities.invokeLater(refresh);
            }
        };
        DIcons.addIconSetListener(set -> onEdt.run());
        ThemeManager.addThemeListener(theme -> onEdt.run());
    }

    /** Whether the current theme is dark: the theme's own word, or else the panel colour's brightness. */
    public static boolean isDark() {
        Optional<DTheme> theme = ThemeManager.current();
        if (theme.isPresent()) {
            return theme.get().isDark();
        }
        Color background = UIManager.getColor("Panel.background");
        return background != null
                && (background.getRed() * 299 + background.getGreen() * 587 + background.getBlue() * 114) / 1000 < 128;
    }

    private static Icon icon(URL base, Optional<URL> doubled, int size) {
        Image one = sized(read(base), size);
        Optional<Image> two = doubled.filter(url -> !url.equals(base)).map(url -> sized(read(url), size * 2));
        return new ImageIcon(two.<Image>map(img -> new BaseMultiResolutionImage(one, img)).orElse(one));
    }

    /** {@code image} at {@code size} pixels square, scaled smoothly now (not lazily) if it isn't already. */
    private static Image sized(Image image, int size) {
        if (image.getWidth(null) == size && image.getHeight(null) == size) {
            return image;
        }
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(image, 0, 0, size, size, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static Image read(URL url) {
        return IMAGES.computeIfAbsent(url, u -> {
            try {
                Image image = ImageIO.read(u);
                if (image == null) {
                    throw new IOException("Not an image: " + u);
                }
                return image;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
