package com.dframework.swing.applet;

import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.export.AppDeckFile;
import com.dframework.swing.plugin.DPluginHost;
import java.io.IOException;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Opens one App Deck file, and nothing else: the main class of an exported App Deck (Export App Deck in the Meta
 * Creator). Its run.sh and run.bat start it with the file:
 *
 * <pre>java -cp "lib/*" com.dframework.swing.applet.DAppletRunner applets/disk-doctor.json</pre>
 *
 * Without one it looks where {@link AppDeckFile#find} does. Its Cartridges are the ones on the class path, and built
 * ones from the {@code cartridges} folder beside its file if there's one ({@link AppDeckFile#prepare}). Given
 * {@code --check} first, it only says whether they're all there.
 */
public final class DAppletRunner {

    private DAppletRunner() {
    }

    public static void main(String[] args) {
        AppDeckFile.prepare(args, DAppletRunner.class);
        if (AppDeckFile.isCheck(args)) {
            System.exit(AppDeckFile.check(args, DAppletRunner.class, DPluginHost.discover(), System.out));
        }
        SwingUtilities.invokeLater(() -> {
            try {
                DApplet applet = DApplet.create(AppletReader.read(AppDeckFile.find(args, DAppletRunner.class)));
                Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dframework-plugin-shutdown"));
                applet.frame().setVisible(true);
            } catch (AppletException | IOException e) {
                System.err.println(e.getMessage());
                JOptionPane.showMessageDialog(null, e.getMessage(), "This App Deck can't start", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }
}
