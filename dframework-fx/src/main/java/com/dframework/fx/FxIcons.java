package com.dframework.fx;

import java.net.URL;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.stage.Screen;

import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.plugin.Plugin;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

/**
 * DFramework's icons ({@link DIcons}) as JavaFX {@link Image}s. Each is loaded
 * at the size the screen needs (double on a HiDPI screen), so draw it at the
 * logical size, as {@link #view} does. Flat icons come in the version that
 * suits the current theme, light or dark.
 *
 * <pre>{@code
 * saveButton.setGraphic(FxIcons.view(FxIcons.small("save", 16), 16));   // null under Classic
 * FxIcons.onChange(() -> saveButton.setGraphic(FxIcons.view(FxIcons.small("save", 16), 16)));
 * }</pre>
 */
public final class FxIcons {

    private static final Map<URL, Image> IMAGES = new ConcurrentHashMap<>();

    private FxIcons() {
    }

    /** The jewel {@code id} for drawing at {@code size} pixels. */
    public static Optional<Image> jewel(String id, int size) {
        return jewel(id, size, IconColour.DEFAULT);
    }

    /** {@link #jewel(String, int)} in {@code colour}, or in its home colour if it has no such version. */
    public static Optional<Image> jewel(String id, int size, IconColour colour) {
        return DIcons.jewel(id, pixels(size), colour).map(FxIcons::image);
    }

    /** The flat icon {@code id} for drawing at {@code size} pixels, light or dark to suit the current theme. */
    public static Optional<Image> spectrum(String id, int size) {
        return spectrum(id, size, IconColour.DEFAULT);
    }

    /** {@link #spectrum(String, int)} in {@code colour}, or in its home colour if it has no such version. */
    public static Optional<Image> spectrum(String id, int size, IconColour colour) {
        return spectrum(id, size, isDark(), colour);
    }

    /** The flat icon {@code id} for a dark background if {@code dark}, or else a light one, whatever the theme. */
    public static Optional<Image> spectrum(String id, int size, boolean dark, IconColour colour) {
        return DIcons.spectrum(id, pixels(size), dark, colour).map(FxIcons::image);
    }

    /**
     * The large icon for {@code id} in the application's icon set: a jewel (or the
     * flat icon, if it has no jewel), a flat icon, or nothing under Classic.
     */
    public static Optional<Image> large(String id, int size) {
        return large(id, size, IconColour.DEFAULT);
    }

    /** {@link #large(String, int)} in {@code colour}. */
    public static Optional<Image> large(String id, int size, IconColour colour) {
        return switch (DIcons.iconSet()) {
            case JEWELS -> jewel(id, size, colour).or(() -> spectrum(id, size, colour));
            case SPECTRUM -> spectrum(id, size, colour);
            case CLASSIC -> Optional.empty();
        };
    }

    /** The flat icon for {@code id}, or nothing under Classic. For menus, buttons and the like. */
    public static Optional<Image> small(String id, int size) {
        return small(id, size, IconColour.DEFAULT);
    }

    /** {@link #small(String, int)} in {@code colour}. */
    public static Optional<Image> small(String id, int size, IconColour colour) {
        return DIcons.iconSet() == IconSet.CLASSIC ? Optional.empty() : spectrum(id, size, colour);
    }

    /**
     * A plugin's picture: from its {@link Plugin#iconId() icon id} in the
     * application's icon set, or else its {@link Plugin#iconUrl()}, or {@code null}.
     */
    public static Image forPlugin(Plugin plugin, int size) {
        return forPlugin(plugin, size, IconColour.DEFAULT);
    }

    /** {@link #forPlugin(Plugin, int)} in {@code colour}. The {@link Plugin#iconUrl()} has only its own colours. */
    public static Image forPlugin(Plugin plugin, int size, IconColour colour) {
        String id = plugin.iconId();
        Optional<Image> themed = id == null ? Optional.empty() : large(id, size, colour);
        if (themed.isPresent()) {
            return themed.get();
        }
        URL classic = plugin.iconUrl();
        return classic == null ? null : image(classic);
    }

    /** {@code image} drawn at {@code size} pixels, or {@code null} for none: for a button's or menu item's graphic. */
    public static Node view(Optional<Image> image, int size) {
        return image.map(img -> {
            ImageView view = new ImageView(img);
            view.setFitWidth(size);
            view.setFitHeight(size);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            return (Node) view;
        }).orElse(null);
    }

    /**
     * Calls {@code refresh} on the JavaFX thread whenever the icon set or the
     * theme changes, so icons can be set again. It is not called now.
     */
    public static void onChange(Runnable refresh) {
        Runnable onFx = () -> {
            if (Platform.isFxApplicationThread()) {
                refresh.run();
            } else {
                Platform.runLater(refresh);
            }
        };
        DIcons.addIconSetListener(set -> onFx.run());
        FxThemeManager.addThemeListener(theme -> onFx.run());
    }

    /** Whether the current theme is dark. */
    public static boolean isDark() {
        return FxThemeManager.current().map(FxTheme::isDark).orElse(false);
    }

    private static Image image(URL url) {
        return IMAGES.computeIfAbsent(url, u -> new Image(u.toExternalForm()));
    }

    /** The file size to load for {@code size} logical pixels on the main screen. */
    private static int pixels(int size) {
        double scale = 1;
        try {
            scale = Math.max(1, Screen.getPrimary().getOutputScaleX());
        } catch (RuntimeException | ExceptionInInitializerError noToolkit) {
            // Not started (a test): one image pixel per logical pixel.
        }
        return (int) Math.ceil(size * scale);
    }
}
