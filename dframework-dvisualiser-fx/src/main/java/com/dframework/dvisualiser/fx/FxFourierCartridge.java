package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Waves;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import javafx.scene.Node;

/** DVisualiser's sine waves and their sum, as a JavaFX Cartridge. */
public final class FxFourierCartridge implements FxPlugin {

    private FxFourierView view;

    /** The plugin host makes it. */
    public FxFourierCartridge() {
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
    public Node createView(FxPluginContext context) {
        view = new FxFourierView(new Waves());
        context.addCommand(DVisualiserInfo.NAME, "Play or Stop the Sine Waves", view::playOrStop);
        return view;
    }
}
