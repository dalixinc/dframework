package com.dframework.core.plugin;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * One plugin's lifecycle, the same in every toolkit: its view is created the
 * first time it is needed, a plugin that fails is contained, show and hide
 * reach it only on a change, and it is disposed at most once. Starting,
 * failing to start and stopping are recorded in the audit log.
 *
 * <p>A toolkit's plugin pane owns one of these and adds only the drawing: it
 * calls {@link #start()}, puts the view (or, if the plugin failed, the
 * {@link #failureMessage()}) on screen, and reports visibility with
 * {@link #setShowing(boolean)}. Not thread-safe: call it on the toolkit's
 * UI thread.
 *
 * @param <V> the toolkit's component type
 */
public final class PluginRuntime<V> {

    private static final System.Logger LOG = System.getLogger(PluginRuntime.class.getName());

    private final Plugin plugin;
    private final PluginServices services;
    private final Supplier<? extends V> createView;
    private V view;
    private Throwable failure;
    private boolean started;
    private boolean showing;
    private boolean disposed;

    /**
     * @param createView builds the plugin's view, typically
     *                   {@code () -> plugin.createView(context)}; called at most once
     */
    public PluginRuntime(Plugin plugin, PluginServices services, Supplier<? extends V> createView) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.services = Objects.requireNonNull(services, "services");
        this.createView = Objects.requireNonNull(createView, "createView");
    }

    public Plugin plugin() {
        return plugin;
    }

    /**
     * Creates the view if that hasn't been tried yet. A plugin that throws, or
     * returns {@code null}, is marked failed rather than passing the error on.
     *
     * @return true if this call did the starting, so the caller should put
     *         the view or failure message on screen; false if it had already
     *         been tried
     */
    public boolean start() {
        if (started || disposed) {
            return false;
        }
        started = true;
        try {
            V created = createView.get();
            if (created == null) {
                throw new IllegalStateException(plugin.getClass().getName() + ".createView returned null");
            }
            view = created;
            services.audit("start", Map.of("plugin", plugin.name()));
        } catch (RuntimeException | LinkageError e) {
            failure = e;
            LOG.log(System.Logger.Level.ERROR, "Plugin " + plugin.id() + " failed to start", e);
            services.audit("start-failed", Map.of("plugin", plugin.name(), "error", String.valueOf(e)));
        }
        return true;
    }

    /** Whether the view has been created (successfully or not). */
    public boolean isStarted() {
        return started;
    }

    /** Whether the plugin threw while creating its view. */
    public boolean isFailed() {
        return failure != null;
    }

    /** Whether the host has shut the plugin down. */
    public boolean isDisposed() {
        return disposed;
    }

    /** The plugin's view, once started successfully. */
    public Optional<V> view() {
        return Optional.ofNullable(view);
    }

    /** Why the plugin failed to start, if it did. */
    public Optional<Throwable> failure() {
        return Optional.ofNullable(failure);
    }

    /** What to show the user in place of a plugin that failed to start. */
    public String failureMessage() {
        return "⚠  " + plugin.name() + " could not start.\n\n" + failure
                + "\n\nThe rest of the application is unaffected. Details are in the log.";
    }

    /**
     * Reports whether the plugin's view is on screen. The plugin hears
     * {@link Plugin#onShow()} or {@link Plugin#onHide()} only when this
     * changes, and only if it started successfully. Becoming visible starts
     * the plugin if needed, but the caller should call {@link #start()} first
     * so that the view is on screen before {@code onShow} runs.
     */
    public void setShowing(boolean nowShowing) {
        if (nowShowing == showing) {
            return;
        }
        showing = nowShowing;
        if (nowShowing) {
            start();
        }
        if (!started || failure != null || disposed) {
            return;
        }
        try {
            if (nowShowing) {
                plugin.onShow();
            } else {
                plugin.onHide();
            }
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING,
                    "Plugin " + plugin.id() + " failed in " + (nowShowing ? "onShow" : "onHide"), e);
        }
    }

    /**
     * Passes a request from another plugin to {@link Plugin#onRequest}. The
     * caller starts the plugin first, as for {@link #setShowing}. A plugin
     * that throws is logged and counts as not understanding.
     *
     * @return what the plugin answered; false if it isn't running
     */
    public boolean request(Map<String, String> request) {
        if (!started || failure != null || disposed) {
            return false;
        }
        try {
            return plugin.onRequest(Map.copyOf(request));
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Plugin " + plugin.id() + " failed in onRequest", e);
            return false;
        }
    }

    public boolean isShowing() {
        return showing;
    }

    /**
     * Shuts the plugin down if it started successfully, and stops all further
     * callbacks. Safe to call more than once.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        if (started && failure == null) {
            try {
                plugin.dispose();
            } catch (RuntimeException e) {
                LOG.log(System.Logger.Level.WARNING, "Plugin " + plugin.id() + " failed while disposing", e);
            }
            services.audit("stop", Map.of("plugin", plugin.name()));
        }
    }
}
