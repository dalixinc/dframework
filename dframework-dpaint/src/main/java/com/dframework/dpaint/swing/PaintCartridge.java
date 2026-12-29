package com.dframework.dpaint.swing;

import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Document;
import com.dframework.core.applet.Recent;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import javax.swing.JComponent;

/** DPaint's one screen, as a Swing Cartridge. */
public final class PaintCartridge implements DPlugin {

    /** The plugin host makes it. */
    public PaintCartridge() {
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
    public JComponent createView(PluginContext context) {
        PaintView view = new PaintView(new Document(Document.recentFiles()), new SwingDialogs(context::component), new SwingClip());
        view.actions().forEach(action -> context.addCommand(DPaintInfo.NAME, action.name(), action.run()));
        return view;
    }
}
