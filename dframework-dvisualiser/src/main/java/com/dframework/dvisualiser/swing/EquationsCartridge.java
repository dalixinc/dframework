package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Sheet;
import com.dframework.dvisualiser.SheetDesk;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import javax.swing.JComponent;

/** DVisualiser's equations and their graph, as a Swing Cartridge. */
public final class EquationsCartridge implements DPlugin {

    /** A curve to start with, so the graph isn't empty, and an example of how to write one. */
    static final String FIRST = "y = x^2";

    private EquationsView view;

    /** The plugin host makes it. */
    public EquationsCartridge() {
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
    public JComponent createView(PluginContext context) {
        Sheet sheet = new Sheet();
        sheet.add(FIRST);
        view = new EquationsView(new SheetDesk(sheet, new SwingAsks(context::component)));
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
