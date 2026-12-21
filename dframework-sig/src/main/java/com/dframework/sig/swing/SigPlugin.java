package com.dframework.sig.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * Signature Manager, a DFramework plugin: checks a download's hash, or its
 * detached GPG signature with the gpg on this computer, and lists the keys on
 * the GPG keyring. It never changes the keyring.
 *
 * <p>Registered in {@code META-INF/services/com.dframework.swing.plugin.DPlugin},
 * so any DFramework Swing host with this jar on its classpath finds it.
 */
public final class SigPlugin implements DPlugin {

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
    public JComponent createView(PluginContext context) {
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
        view.focusFile();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
