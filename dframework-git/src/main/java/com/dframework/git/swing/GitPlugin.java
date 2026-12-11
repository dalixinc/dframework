package com.dframework.git.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.git.GitInfo;
import com.dframework.swing.command.Command;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * Git Browser, a DFramework plugin: explore a git repository through common
 * read-only commands and its raw objects (commits, trees, blobs, tags), seeing
 * and auditing every git command run, with an optional AI explanation.
 *
 * <p>Read-only by design: there's a fixed menu of commands that can't change
 * the repository, no way to type an arbitrary one, and git runs with
 * {@code GIT_OPTIONAL_LOCKS=0} so even status refreshes aren't written.
 */
public final class GitPlugin implements DPlugin {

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
    public JComponent createView(PluginContext context) {
        view = new GitView(context);
        context.addCommand(Command.of(GitInfo.NAME, "Open Repository", view::openRepository));
        context.addCommand(Command.of(GitInfo.NAME, "Run Command", view::runPreset));
        context.addCommand(Command.of(GitInfo.NAME, "Copy Command", view::copyCommand));
        context.addCommand(Command.of(GitInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood));
        if (view.canExplain()) {
            context.addCommand(Command.of(GitInfo.NAME, "Explain Output with AI", view::explainLast));
        }
        return view;
    }

    @Override
    public void onShow() {
        view.openDefaultRepository();
        view.focusFirstField();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
