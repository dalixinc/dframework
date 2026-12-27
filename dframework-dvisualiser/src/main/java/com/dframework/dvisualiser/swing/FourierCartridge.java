package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Waves;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import javax.swing.JComponent;

/** DVisualiser's sine waves and their sum, as a Swing Cartridge. */
public final class FourierCartridge implements DPlugin {

    private FourierView view;

    /** The plugin host makes it. */
    public FourierCartridge() {
        // Nothing to set up until its view is made.
    }

    @Override
    public String id() {
        return DVisualiserInfo.FOURIER_ID;
    }

    @Override
    public String name() {
        return DVisualiserInfo.FOURIER_NAME;
    }

    @Override
    public String description() {
        return DVisualiserInfo.FOURIER_DESCRIPTION;
    }

    @Override
    public String category() {
        return DVisualiserInfo.NAME;
    }

    @Override
    public String iconId() {
        return DVisualiserInfo.FOURIER_ICON;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new FourierView(new Waves());
        context.addCommand(DVisualiserInfo.NAME, "Play or Stop the Sine Waves", view::playOrStop);
        return view;
    }
}
