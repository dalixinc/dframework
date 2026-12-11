package com.dframework.dig.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.dig.DigInfo;
import com.dframework.swing.command.Command;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * DNS Dig, a DFramework plugin: look up DNS records with the {@code dig}
 * command, see the parsed answers and the raw output, and see (and copy)
 * exactly which command runs. Every run is recorded in the audit log.
 *
 * <p>Registered in {@code META-INF/services/com.dframework.swing.plugin.DPlugin},
 * so any DFramework Swing host with this jar on its classpath finds it.
 */
public final class DigPlugin implements DPlugin {

    private DigView view;

    @Override
    public String id() {
        return DigInfo.ID;
    }

    @Override
    public String name() {
        return DigInfo.NAME;
    }

    @Override
    public String description() {
        return DigInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return DigInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return DigInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new DigView(context);
        context.addCommand(Command.of("DNS Dig", "Run Lookup", view::run));
        context.addCommand(Command.of("DNS Dig", "Copy Command", view::copyCommand));
        context.addCommand(Command.of("DNS Dig", "Show or Hide Under the Hood", view::toggleUnderTheHood));
        if (view.canExplain()) {
            context.addCommand(Command.of("DNS Dig", "Explain Result with AI", view::explainResult));
        }
        return view;
    }

    @Override
    public void onShow() {
        view.focusName();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
