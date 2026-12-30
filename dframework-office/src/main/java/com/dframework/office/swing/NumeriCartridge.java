package com.dframework.office.swing;

import com.dframework.office.OfficeInfo;
import com.dframework.office.numeri.BookDesk;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import javax.swing.JComponent;

/** DNumeri, Office's spreadsheet, as a Swing Cartridge. */
public final class NumeriCartridge implements DPlugin {

    /** The plugin host makes it. */
    public NumeriCartridge() {
        // Nothing to set up until its view is made.
    }

    @Override
    public String id() {
        return OfficeInfo.NUMERI_ID;
    }

    @Override
    public String name() {
        return OfficeInfo.NUMERI_NAME;
    }

    @Override
    public String description() {
        return OfficeInfo.NUMERI_DESCRIPTION;
    }

    @Override
    public String category() {
        return OfficeInfo.NAME;
    }

    @Override
    public String iconId() {
        return OfficeInfo.NUMERI_ICON;
    }

    @Override
    public JComponent createView(PluginContext context) {
        SwingAsks asks = new SwingAsks(context::component);
        NumeriView view = new NumeriView(new BookDesk(new NumeriAsks(asks), OfficeInfo.recentWorkbooks(), OfficeInfo.recovery()), asks);
        view.commands().all().stream().filter(command -> !command.hint().isEmpty())
                .forEach(command -> context.addCommand(OfficeInfo.NUMERI_NAME, command.words(), () -> view.run(command)));
        return view;
    }
}
