package com.dframework.dpaint.fx;

import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Document;
import com.dframework.core.applet.Recent;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import javafx.scene.Node;

/** DPaint's one screen, as a JavaFX Cartridge. */
public final class FxPaintCartridge implements FxPlugin {

    /** The plugin host makes it. */
    public FxPaintCartridge() {
        // Nothing to set up until its view is made.
    }

    @Override
    public String id() {
        return DPaintInfo.PAINT_ID;
    }

    @Override
    public String name() {
        return DPaintInfo.PAINT_NAME;
    }

    @Override
    public String description() {
        return DPaintInfo.PAINT_DESCRIPTION;
    }

    @Override
    public String category() {
        return DPaintInfo.NAME;
    }

    @Override
    public String iconId() {
        return DPaintInfo.PAINT_ICON;
    }

    @Override
    public Node createView(FxPluginContext context) {
        FxPaintView view = new FxPaintView(new Document(Document.recentFiles()),
                new FxDialogs(() -> context.node().getScene().getWindow()), new FxClip());
        view.actions().forEach(action -> context.addCommand(DPaintInfo.NAME, action.name(), action.run()));
        return view;
    }
}
