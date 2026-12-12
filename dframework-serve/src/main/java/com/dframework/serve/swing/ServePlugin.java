package com.dframework.serve.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.serve.ServeInfo;
import com.dframework.swing.command.Command;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * The D Server, a DFramework plugin: serve a folder over HTTP with the JDK's
 * own file server, watch each request arrive, and see (and copy) the
 * {@code jwebserver} command that does the same. Starting and stopping are
 * recorded in the audit log.
 *
 * <p>Registered in {@code META-INF/services/com.dframework.swing.plugin.DPlugin},
 * so any DFramework Swing host with this jar on its classpath finds it.
 */
public final class ServePlugin implements DPlugin {

    private ServeView view;

    @Override
    public String id() {
        return ServeInfo.ID;
    }

    @Override
    public String name() {
        return ServeInfo.NAME;
    }

    @Override
    public String description() {
        return ServeInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return ServeInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return ServeInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new ServeView(context);
        context.addCommand(Command.of("D Server", "Start Serving", view::start));
        context.addCommand(Command.of("D Server", "Stop Serving", view::stop));
        context.addCommand(Command.of("D Server", "Open in Browser", view::openInBrowser));
        context.addCommand(Command.of("D Server", "Copy Command", view::copyCommand));
        context.addCommand(Command.of("D Server", "Show or Hide Under the Hood", view::toggleUnderTheHood));
        if (view.canExplain()) {
            context.addCommand(Command.of("D Server", "Explain Requests with AI", view::explainRequests));
        }
        return view;
    }

    @Override
    public void onShow() {
        view.focusFolder();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
