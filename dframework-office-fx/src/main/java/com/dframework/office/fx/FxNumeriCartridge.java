package com.dframework.office.fx;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.office.OfficeInfo;
import com.dframework.office.numeri.BookDesk;
import javafx.scene.Node;

/** DNumeri, Office's spreadsheet, as a JavaFX Cartridge. */
public final class FxNumeriCartridge implements FxPlugin {

    /** The plugin host makes it. */
    public FxNumeriCartridge() {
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
    public Node createView(FxPluginContext context) {
        FxAsks asks = new FxAsks(() -> context.node().getScene().getWindow());
        FxNumeriView view = new FxNumeriView(new BookDesk(new FxNumeriAsks(asks), OfficeInfo.recentWorkbooks(), OfficeInfo.recovery()), asks);
        view.commands().all().stream().filter(command -> !command.hint().isEmpty())
                .forEach(command -> context.addCommand(OfficeInfo.NUMERI_NAME, command.words(), () -> view.run(command)));
        return view;
    }
}
