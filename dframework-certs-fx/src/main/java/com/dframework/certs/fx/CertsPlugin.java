package com.dframework.certs.fx;

import java.net.URL;
import java.time.Clock;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.certs.CertInspector;
import com.dframework.certs.CertsAsk;
import com.dframework.certs.CertsInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * The Certificate Inspector for JavaFX hosts: a server's whole TLS
 * certificate chain, who signed what and when each expires, checked the way
 * Java's HTTPS client would. It shows the {@code openssl s_client} command
 * that shows the same chain, and records each inspection in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered
 * settings and audit history. Registered with {@code provides} in its module
 * and in {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a
 * host finds it on the module path or the class path.
 */
public final class CertsPlugin implements FxPlugin {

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
    public Node createView(FxPluginContext context) {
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
        Platform.runLater(view::focusAddress);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
