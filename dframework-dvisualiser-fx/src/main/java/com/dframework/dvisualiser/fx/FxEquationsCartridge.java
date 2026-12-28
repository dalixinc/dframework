package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Sheet;
import com.dframework.dvisualiser.SheetDesk;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import javafx.scene.Node;

/** DVisualiser's equations and their graph, as a JavaFX Cartridge. */
public final class FxEquationsCartridge implements FxPlugin {

    /** A curve to start with, so the graph isn't empty, and an example of how to write one. */
    static final String FIRST = "y = x^2";

    private FxEquationsView view;

    /** The plugin host makes it. */
    public FxEquationsCartridge() {
        // Nothing to set up until its view is made.
    }

    @Override
    public String id() {
        return DVisualiserInfo.EQUATIONS_ID;
    }

    @Override
    public String name() {
        return DVisualiserInfo.EQUATIONS_NAME;
    }

    @Override
    public String description() {
        return DVisualiserInfo.EQUATIONS_DESCRIPTION;
    }

    @Override
    public String category() {
        return DVisualiserInfo.NAME;
    }

    @Override
    public String iconId() {
        return DVisualiserInfo.EQUATIONS_ICON;
    }

    @Override
    public Node createView(FxPluginContext context) {
        Sheet sheet = new Sheet();
        sheet.add(FIRST);
        view = new FxEquationsView(new SheetDesk(sheet, new FxAsks(() -> context.node().getScene().getWindow())));
        context.addCommand(DVisualiserInfo.NAME, "New Equations", view::startNew);
        context.addCommand(DVisualiserInfo.NAME, "Open Equations", view::open);
        context.addCommand(DVisualiserInfo.NAME, "Save the Equations", view::save);
        context.addCommand(DVisualiserInfo.NAME, "Save the Equations As", view::saveAs);
        context.addCommand(DVisualiserInfo.NAME, "Add Equation", view::addEquation);
        context.addCommand(DVisualiserInfo.NAME, "Choose the Range of x", () -> view.choose(view.x));
        context.addCommand(DVisualiserInfo.NAME, "Choose the Range of y", () -> view.choose(view.y));
        return view;
    }
}
