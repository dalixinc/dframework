package com.dframework.git.fx;

import java.net.URL;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.git.GitInfo;

/**
 * The Git Browser for JavaFX hosts: explore a git repository, read-only,
 * with preset commands, a commit graph and an object inspector, and see (and
 * copy) every command that runs. Each one is recorded in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered
 * settings and audit history. Registered with {@code provides} in its module
 * and in {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a
 * host finds it on the module path or the class path.
 */
public final class GitPlugin implements FxPlugin {

    private GitView view;

    @Override
    public String id() {
        return GitInfo.ID;
    }

    @Override
    public String name() {
        return GitInfo.NAME;
    }

    @Override
    public String description() {
        return GitInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return GitInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return GitInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new GitView(context);
        context.addCommand(GitInfo.NAME, "Open Repository", view::openRepository);
        context.addCommand(GitInfo.NAME, "Run Command", view::runPreset);
        context.addCommand(GitInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(GitInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        if (view.canExplain()) {
            context.addCommand(GitInfo.NAME, "Explain Output with AI", view::explainLast);
        }
        return view;
    }

    @Override
    public void onShow() {
        view.openDefaultRepository();
        Platform.runLater(view::focusFirstField);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
