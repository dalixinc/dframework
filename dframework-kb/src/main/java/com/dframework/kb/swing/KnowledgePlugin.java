package com.dframework.kb.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.kb.KnowledgeArticle;
import com.dframework.kb.KnowledgeBaseInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * A Knowledge Base entry, for Swing: listed under Knowledge Base on the Outlook bar, it opens its article. The
 * entries themselves are {@link ControlMKnowledgePlugin}, {@link JavaKnowledgePlugin} and
 * {@link SecurityKnowledgePlugin}.
 */
abstract class KnowledgePlugin implements DPlugin {

    private final KnowledgeArticle entry;
    private KnowledgeView view;

    KnowledgePlugin(KnowledgeArticle entry) {
        this.entry = entry;
    }

    @Override
    public String id() {
        return entry.id();
    }

    @Override
    public String name() {
        return entry.name();
    }

    @Override
    public String description() {
        return entry.description();
    }

    @Override
    public String category() {
        return KnowledgeBaseInfo.CATEGORY;
    }

    @Override
    public URL iconUrl() {
        return entry.iconUrl();
    }

    @Override
    public String iconId() {
        return entry.iconId();
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new KnowledgeView(entry);
        if (entry.isAvailable()) {
            context.addCommand(entry.name(), "Go to Contents", view::focusContents);
            context.addCommand(entry.name(), "Back to Top", view::toTop);
        }
        return view;
    }

    @Override
    public void onShow() {
        view.focusContents();
    }
}
