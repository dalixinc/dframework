package com.dframework.fx.applet;

import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.export.AppDeckFile;
import com.dframework.fx.plugin.FxPluginHost;
import java.io.IOException;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * Opens one App Deck file, and nothing else: the main class of an exported App Deck (Export App Deck in the Meta
 * Creator). Its run.sh and run.bat start it on the module path with the file:
 *
 * <pre>java --module-path lib --add-modules=ALL-MODULE-PATH
 *     --module com.dframework.fx/com.dframework.fx.applet.FxAppletRunner applets/disk-doctor.json</pre>
 *
 * {@code ALL-MODULE-PATH}, because the Cartridges are found with ServiceLoader and no module requires them. Without a
 * file it looks where {@link AppDeckFile#find} does. Given {@code --check} first, it only says whether its Cartridges
 * are all there, without starting JavaFX.
 */
public final class FxAppletRunner extends Application {

    private FxApplet applet;

    /** JavaFX makes it, from {@link #main}. */
    public FxAppletRunner() {
        // Nothing to set up until JavaFX calls start.
    }

    public static void main(String[] args) {
        AppDeckFile.prepare(args, FxAppletRunner.class);
        if (AppDeckFile.isCheck(args)) {
            System.exit(AppDeckFile.check(args, FxAppletRunner.class, FxPluginHost.discover(), System.out));
        }
        launch(args);
    }

    @Override
    public void start(Stage ignored) {
        try {
            String[] args = getParameters().getRaw().toArray(String[]::new);
            applet = FxApplet.create(AppletReader.read(AppDeckFile.find(args, FxAppletRunner.class)));
            applet.stage().show();
        } catch (AppletException | IOException e) {
            System.err.println(e.getMessage());
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setHeaderText("This App Deck can't start");
            box.showAndWait();
            Platform.exit();
        }
    }

    @Override
    public void stop() {
        if (applet != null) {
            applet.dispose();
        }
    }
}
