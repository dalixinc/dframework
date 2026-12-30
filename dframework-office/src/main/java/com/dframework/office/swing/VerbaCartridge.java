package com.dframework.office.swing;

import com.dframework.office.OfficeInfo;
import com.dframework.office.verba.Desk;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import javax.swing.JComponent;

/** DVerba, Office's word processor, as a Swing Cartridge. */
public final class VerbaCartridge implements DPlugin {

    /** The plugin host makes it. */
    public VerbaCartridge() {
        // Nothing to set up until its view is made.
    }

    @Override
    public String id() {
        return OfficeInfo.VERBA_ID;
    }

    @Override
    public String name() {
        return OfficeInfo.VERBA_NAME;
    }

    @Override
    public String description() {
        return OfficeInfo.VERBA_DESCRIPTION;
    }

    @Override
    public String category() {
        return OfficeInfo.NAME;
    }

    @Override
    public String iconId() {
        return OfficeInfo.VERBA_ICON;
    }

    @Override
    public JComponent createView(PluginContext context) {
        SwingAsks asks = new SwingAsks(context::component);
        VerbaView view = new VerbaView(new Desk(asks, OfficeInfo.recentFiles(), OfficeInfo.recovery()), asks);
        view.commands().all().stream().filter(command -> !command.hint().isEmpty())
                .forEach(command -> context.addCommand(OfficeInfo.VERBA_NAME, command.words(), command.run()));
        return view;
    }
}
