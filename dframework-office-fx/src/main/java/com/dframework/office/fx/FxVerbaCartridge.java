package com.dframework.office.fx;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.office.OfficeInfo;
import com.dframework.office.verba.Desk;
import javafx.scene.Node;

/** DVerba, Office's word processor, as a JavaFX Cartridge. */
public final class FxVerbaCartridge implements FxPlugin {

    /** The plugin host makes it. */
    public FxVerbaCartridge() {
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
    public Node createView(FxPluginContext context) {
        FxAsks asks = new FxAsks(() -> context.node().getScene().getWindow());
        FxVerbaView view = new FxVerbaView(new Desk(asks, OfficeInfo.recentFiles(), OfficeInfo.recovery()), asks);
        view.commands().all().stream().filter(command -> !command.hint().isEmpty())
                .forEach(command -> context.addCommand(OfficeInfo.VERBA_NAME, command.words(), command.run()));
        return view;
    }
}
