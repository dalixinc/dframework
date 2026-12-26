package com.dframework.processor.fx;

import java.net.URL;

import javafx.scene.Node;

import com.dframework.processor.ProcessorInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/** How a Processor Works, for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after General Relativity. */
public final class ProcessorPlugin implements FxPlugin {

    private ProcessorView view;

    @Override
    public String id() {
        return ProcessorInfo.ID;
    }

    @Override
    public String name() {
        return ProcessorInfo.NAME;
    }

    @Override
    public String description() {
        return ProcessorInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return ProcessorInfo.CATEGORY;
    }

    @Override
    public int order() {
        return ProcessorInfo.ORDER;
    }

    @Override
    public URL iconUrl() {
        return ProcessorInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return ProcessorInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new ProcessorView();
        context.addCommand(ProcessorInfo.NAME, "Next Stage of the Processor", view::next);
        context.addCommand(ProcessorInfo.NAME, "Background on How a Processor Works", view::showBackground);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
