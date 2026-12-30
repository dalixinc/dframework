package com.dframework.fxdemo;

import com.dframework.core.audit.AuditLog;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javafx.application.Platform;

/**
 * Opens the screen of every JavaFX Cartridge, and says which couldn't start. A test runs it in a Java of its own, with the Cartridges as
 * modules, as an export and Master Studio have them. The other tests run without modules, where a module's hidden files can still be read.
 */
final class OpenEveryCartridge {

    private OpenEveryCartridge() {
    }

    public static void main(String[] args) throws Exception {
        Platform.startup(() -> { });
        Preferences settings = Preferences.userRoot().node("com/dframework/test/open-" + UUID.randomUUID());
        try {
            FutureTask<Integer> opening = new FutureTask<>(() -> {
                FxPluginHost host = new FxPluginHost(AuditLog.inMemory(), settings);
                int failed = 0;
                for (FxPlugin plugin : FxPluginHost.discover()) {
                    FxPluginPane pane = host.mount(plugin);
                    pane.start();
                    boolean module = plugin.getClass().getModule().isNamed();
                    System.out.println((pane.isFailed() ? "FAILED " : module ? "opened " : "NOT A MODULE ") + plugin.id());
                    failed += pane.isFailed() || !module ? 1 : 0;
                }
                host.disposeAll();
                return failed;
            });
            Platform.runLater(opening);
            int failed = opening.get(45, TimeUnit.SECONDS);
            System.out.println(failed == 0 ? "Every Cartridge opened." : failed + " didn't open.");
            settings.removeNode();
            System.exit(failed == 0 ? 0 : 1);
        } catch (Exception e) {
            e.printStackTrace();
            settings.removeNode();
            System.exit(2);
        }
    }
}
