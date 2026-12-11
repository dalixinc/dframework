package com.dframework.swing.dialog;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.UIManager;

import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;
import com.dframework.swing.util.DResources;
import com.dframework.swing.util.SwingIcons;

/**
 * Chooses the icons shown on {@link javax.swing.JOptionPane} dialogs across the
 * whole application.
 *
 * <p>The icons are installed as {@link UIManager} overrides, so they apply to
 * every option pane, including plain {@code JOptionPane.showMessageDialog}
 * calls and {@link com.dframework.swing.close.ConfirmCloser}, and they survive
 * theme changes.
 *
 * <pre>{@code
 * MessageIcons.use(MessageIcons.Style.ANIMATED);   // spinning road signs
 * MessageIcons.use(MessageIcons.Style.SPECTRUM);   // Erin's flat icons, light or dark
 * MessageIcons.use(MessageIcons.Style.LOOK_AND_FEEL);   // back to the theme's own
 * }</pre>
 */
public final class MessageIcons {

    /** A set of dialog icons. */
    public enum Style {
        /** Whatever the current look and feel provides. */
        LOOK_AND_FEEL,
        /** DFramework's classic animated GIFs. Eye-catching; perhaps best kept for demos. */
        ANIMATED,
        /**
         * The flat Spectrum Collection (by Erin, Image 7 Synthetics): info,
         * warning, error and, for questions, help. They follow the theme, light
         * or dark.
         */
        SPECTRUM
    }

    private static volatile Style current = Style.LOOK_AND_FEEL;

    /** Puts the Spectrum icons back after a theme change, in that theme's light or dark version. */
    private static final Consumer<DTheme> RESTYLE = theme -> {
        if (current == Style.SPECTRUM) {
            install(Style.SPECTRUM);
        }
    };

    static {
        ThemeManager.addThemeListener(RESTYLE);
    }


    private MessageIcons() {
    }

    /** Switches every option pane to {@code style}. Affects dialogs opened afterwards. */
    public static void use(Style style) {
        Objects.requireNonNull(style, "style");
        current = style;
        install(style);
    }

    private static void install(Style style) {
        for (MessageType type : MessageType.values()) {
            UIManager.put(type.uiKey(), switch (style) {
                case ANIMATED -> animated(type);
                case SPECTRUM -> spectrum(type);
                case LOOK_AND_FEEL -> null;
            });
        }
    }

    /** The style most recently passed to {@link #use(Style)}. */
    public static Style current() {
        return current;
    }

    /**
     * Overrides the icon for one message type, e.g. to put your own logo on
     * information dialogs. {@code null} reverts that type to the look and feel.
     */
    public static void set(MessageType type, Icon icon) {
        UIManager.put(type.uiKey(), icon);
    }

    /** The icon dialogs of {@code type} will currently show. */
    public static Icon get(MessageType type) {
        return UIManager.getIcon(type.uiKey());
    }

    /** The flat Spectrum icon for {@code type}, at 32 pixels, for the current theme. */
    public static Icon spectrum(MessageType type) {
        String id = switch (type) {
            case INFORMATION -> "info";
            case WARNING -> "warning";
            case ERROR -> "error";
            case QUESTION -> "help";
        };
        return SwingIcons.spectrum(id, 32).orElseThrow();
    }

    /** DFramework's animated icon for {@code type}, for one-off use on a single dialog. */
    public static ImageIcon animated(MessageType type) {
        String name = "animated/" + type.name().toLowerCase(Locale.ROOT) + ".gif";
        return DResources.icon(name).orElseThrow();
    }
}
