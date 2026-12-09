package com.dframework.swing.plugin;

import java.net.URL;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;

import com.dframework.core.plugin.Plugin;

/**
 * A self-contained application that a DFramework Swing host can display, in
 * the spirit of an ActiveX control: the host knows only this interface, and
 * the plugin brings its own user interface and behaviour.
 *
 * <p>The identity and lifecycle methods ({@code id}, {@code name},
 * {@code onShow}, {@code dispose} and so on) come from the toolkit-neutral
 * {@link Plugin}, which the JavaFX {@code FxPlugin} shares; this interface
 * adds the Swing view.
 *
 * <p>Plugins are found with {@link java.util.ServiceLoader}. To ship one, put
 * the implementation in a jar along with a file
 * {@code META-INF/services/com.dframework.swing.plugin.DPlugin} naming the class.
 * On the classpath, it is then picked up by {@link DPluginHost#discover()}
 * with no change to the host application. The class needs a public no-argument
 * constructor.
 *
 * <p>Each instance is one running copy of the app. Its view is created lazily,
 * the first time the user opens it, and always on the event dispatch thread.
 */
public interface DPlugin extends Plugin {

    /**
     * Icon for navigation, ideally 32×32; {@code null} for none. By default,
     * the image at {@link #iconUrl()}. Override it to draw one in code.
     */
    default Icon icon() {
        URL url = iconUrl();
        return url == null ? null : new ImageIcon(url);
    }

    /**
     * Builds the plugin's user interface. Called once, on the event dispatch
     * thread, when the user first opens the plugin. If it throws, the host
     * shows the error in place of the plugin and carries on.
     */
    JComponent createView(PluginContext context);
}
