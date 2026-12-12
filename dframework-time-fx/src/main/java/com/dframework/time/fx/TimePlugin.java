package com.dframework.time.fx;

import java.net.URL;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.time.TimeInfo;

/**
 * Time in Java for JavaFX hosts: a talk on why time is hard, from
 * {@code java.util.Date} in 1996 to {@code java.time}, then GPS and
 * Einstein. Every example is compiled and run live, can be edited in front
 * of the audience, and is recorded in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered
 * settings (the lesson reached, presenter mode) and audit history.
 */
public final class TimePlugin implements FxPlugin {

    private TimeView view;

    @Override
    public String id() {
        return TimeInfo.ID;
    }

    @Override
    public String name() {
        return TimeInfo.NAME;
    }

    @Override
    public String description() {
        return TimeInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return TimeInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return TimeInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new TimeView(context);
        context.addCommand(TimeInfo.NAME, "Next Lesson", view::nextLesson);
        context.addCommand(TimeInfo.NAME, "Previous Lesson", view::previousLesson);
        context.addCommand(TimeInfo.NAME, "Run Both Examples", view::runBothExamples);
        context.addCommand(TimeInfo.NAME, "Presenter Mode On or Off", view::togglePresenterMode);
        context.addCommand(TimeInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        if (view.canExplain()) {
            context.addCommand(TimeInfo.NAME, "Explain Last Example with AI", view::explainLast);
        }
        return view;
    }

    @Override
    public void onShow() {
        view.warmUp();
        Platform.runLater(view::onShow);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
