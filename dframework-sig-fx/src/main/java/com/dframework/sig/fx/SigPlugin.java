package com.dframework.sig.fx;

import java.net.URL;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;

/**
 * Signature Manager for JavaFX hosts: checks a download's hash, or its
 * detached GPG signature with the gpg on this computer, and lists the keys on
 * the GPG keyring. It never changes the keyring.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered
 * settings and audit history. Registered with {@code provides} in its module
 * and in {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a
 * host finds it on the module path or the class path.
 */
public final class SigPlugin implements FxPlugin {

    private final SigSetup setup;
    private SigView view;

    public SigPlugin() {
        this(SigSetup.current());
    }

    /** For tests: a throwaway keyring, through {@code GNUPGHOME}. */
    SigPlugin(SigSetup setup) {
        this.setup = setup;
    }

    @Override
    public String id() {
        return SigInfo.ID;
    }

    @Override
    public String name() {
        return SigInfo.NAME;
    }

    @Override
    public String description() {
        return SigInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return SigInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return SigInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new SigView(context, setup);
        context.addCommand(SigInfo.NAME, "Choose File to Check", view::browseFile);
        context.addCommand(SigInfo.NAME, "Check Hash", view::checkHash);
        context.addCommand(SigInfo.NAME, "Copy Computed Hash", view::copyHash);
        context.addCommand(SigInfo.NAME, "Load Checksum File", view::browseChecksums);
        context.addCommand(SigInfo.NAME, "Verify Signature", view::verify);
        context.addCommand(SigInfo.NAME, "Copy Fingerprint", view::copyFingerprint);
        context.addCommand(SigInfo.NAME, "Show Keyring Keys", view::showKeys);
        context.addCommand(SigInfo.NAME, "Stop", view::stop);
        context.addCommand(SigInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        return view;
    }

    @Override
    public void onShow() {
        Platform.runLater(view::focusFile);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
