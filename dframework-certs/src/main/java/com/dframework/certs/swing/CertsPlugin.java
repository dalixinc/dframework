package com.dframework.certs.swing;

import java.net.URL;
import java.time.Clock;
import java.util.function.Supplier;

import javax.swing.JComponent;

import com.dframework.certs.CertInspector;
import com.dframework.certs.CertsAsk;
import com.dframework.certs.CertsInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * The Certificate Inspector, a DFramework plugin: a server's whole TLS
 * certificate chain, who signed what and when each expires, checked the way
 * Java's HTTPS client would. It shows the {@code openssl s_client} command
 * that shows the same chain, and records each inspection in the audit log.
 *
 * <p>Registered in {@code META-INF/services/com.dframework.swing.plugin.DPlugin},
 * so any DFramework Swing host with this jar on its classpath finds it.
 */
public final class CertsPlugin implements DPlugin {

    private final Supplier<CertInspector> engine;
    private CertsView view;

    public CertsPlugin() {
        this(CertInspector::new);
    }

    /** For tests: an engine trusting a test authority. */
    CertsPlugin(Supplier<CertInspector> engine) {
        this.engine = engine;
    }

    @Override
    public String id() {
        return CertsInfo.ID;
    }

    @Override
    public String name() {
        return CertsInfo.NAME;
    }

    @Override
    public String description() {
        return CertsInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return CertsInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return CertsInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new CertsView(context, engine.get(), Clock.systemDefaultZone());
        context.addCommand(CertsInfo.NAME, "Inspect Server", view::inspect);
        context.addCommand(CertsInfo.NAME, "Copy Selected Certificate", view::copyCertificate);
        context.addCommand(CertsInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(CertsInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        if (view.canExplain()) {
            for (CertsAsk ask : CertsAsk.values()) {
                context.addCommand(CertsInfo.NAME, ask.command(), () -> view.ask(ask));
            }
        }
        return view;
    }

    @Override
    public void onShow() {
        view.focusAddress();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
