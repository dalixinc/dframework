package com.dframework.swing.plugin;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Image;
import java.awt.event.HierarchyEvent;
import java.io.Serial;
import java.util.Map;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;

import com.dframework.core.icon.IconColour;
import com.dframework.core.plugin.PluginRuntime;
import com.dframework.swing.util.SwingIcons;

/**
 * Hosts one {@link DPlugin}: a slim header with the plugin's icon, name and
 * description, and the plugin's own view beneath it.
 *
 * <p>The view is created the first time the pane is shown, so unused plugins
 * cost nothing. If the plugin fails while starting, the pane shows what went
 * wrong instead, and the rest of the application is unaffected. Created by
 * {@link DPluginHost#mount(DPlugin)}. The lifecycle itself is the shared
 * {@link PluginRuntime}; this class adds the Swing drawing.
 */
public class DPluginPane extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient DPlugin plugin;
    private final transient PluginContext context;
    private final transient PluginRuntime<JComponent> runtime;
    private final JPanel header = new JPanel(new BorderLayout(8, 0));

    /**
     * @param name   what to call it here, usually the plugin's own name
     * @param colour the colour of its icon
     */
    DPluginPane(DPlugin plugin, String name, IconColour colour, PluginContextFactory contexts) {
        super(new BorderLayout());
        this.plugin = plugin;
        this.context = contexts.create(plugin, this);
        this.runtime = new PluginRuntime<>(plugin, context, () -> plugin.createView(context));

        JLabel title = new JLabel(name, headerIcon(plugin, colour), SwingConstants.LEADING);
        SwingIcons.onChange(() -> title.setIcon(headerIcon(plugin, colour)));
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() * 1.15f));
        title.setIconTextGap(8);
        JLabel description = new JLabel(plugin.description());
        description.setEnabled(false);
        header.add(title, BorderLayout.WEST);
        header.add(description, BorderLayout.CENTER);
        header.setBorder(BorderFactory.createEmptyBorder(8, 12, 6, 12));
        add(header, BorderLayout.NORTH);

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) {
                    start();
                }
                runtime.setShowing(isShowing());
            }
        });
    }

    /** Creates the plugin's view and hands it the context; the factory is the host's. */
    @FunctionalInterface
    interface PluginContextFactory {
        PluginContext create(DPlugin plugin, DPluginPane pane);
    }

    public DPlugin getPlugin() {
        return plugin;
    }

    public PluginContext getContext() {
        return context;
    }

    /** Whether the plugin's view has been created (successfully or not). */
    public boolean isStarted() {
        return runtime.isStarted();
    }

    /** Whether the plugin threw while creating its view. */
    public boolean isFailed() {
        return runtime.isFailed();
    }

    /** Why the plugin couldn't start, if it couldn't. */
    public Optional<Throwable> getFailure() {
        return runtime.failure();
    }

    /** The plugin's view, once started. */
    public Optional<JComponent> getView() {
        return runtime.view();
    }

    /** Shows or hides the name-and-description header. */
    public void setHeaderVisible(boolean visible) {
        header.setVisible(visible);
    }

    /** Starts the plugin now rather than waiting for it to be shown. */
    public void start() {
        if (!runtime.start()) {
            return;
        }
        add(runtime.view().orElseGet(this::failureView), BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /** Starts the plugin if needed and passes it a request from another plugin. */
    boolean request(Map<String, String> request) {
        start();
        return runtime.request(request);
    }

    /** Shuts the plugin down. The host calls this; it is safe to call twice. */
    void dispose() {
        runtime.dispose();
    }

    private JComponent failureView() {
        JTextArea text = new JTextArea(runtime.failureMessage());
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        return new JScrollPane(text);
    }

    /** The plugin's flat icon, or its own icon at 20 pixels under Classic or without an icon id. */
    private static Icon headerIcon(DPlugin plugin, IconColour colour) {
        String id = plugin.iconId();
        return Optional.ofNullable(id).flatMap(i -> SwingIcons.small(i, 24, colour)).orElseGet(() -> small(plugin.icon()));
    }

    private static Icon small(Icon icon) {
        if (icon instanceof ImageIcon image && (icon.getIconWidth() > 20 || icon.getIconHeight() > 20)) {
            return new ImageIcon(image.getImage().getScaledInstance(20, 20, Image.SCALE_SMOOTH));
        }
        return icon;
    }
}
