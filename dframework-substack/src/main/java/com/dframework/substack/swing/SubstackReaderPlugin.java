package com.dframework.substack.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.substack.FeedSource;
import com.dframework.substack.HttpFeedSource;
import com.dframework.substack.SubstackReaderInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * Substack RSS reader, for Swing: the public RSS feeds of the Substack publications the reader adds, with no
 * sign-in. Publications can be hidden and shown, and the posts filtered by a subject.
 */
public final class SubstackReaderPlugin implements DPlugin {

    private final FeedSource source;
    private SubstackReaderView view;

    public SubstackReaderPlugin() {
        this(new HttpFeedSource());
    }

    /** For tests: saved sample feeds in place of the web. */
    SubstackReaderPlugin(FeedSource source) {
        this.source = source;
    }

    @Override
    public String id() {
        return SubstackReaderInfo.ID;
    }

    @Override
    public String name() {
        return SubstackReaderInfo.NAME;
    }

    @Override
    public String description() {
        return SubstackReaderInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return SubstackReaderInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return SubstackReaderInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new SubstackReaderView(context, source);
        String n = SubstackReaderInfo.NAME;
        context.addCommand(n, "Add Publication", view::focusAddress);
        context.addCommand(n, "Refresh Feeds", view::refresh);
        context.addCommand(n, "Clear Subject Filter", view::clearSubject);
        return view;
    }

    @Override
    public void onShow() {
        view.focusFirst();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
