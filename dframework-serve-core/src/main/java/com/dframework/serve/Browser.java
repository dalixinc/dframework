package com.dframework.serve;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Opens an address in the default browser by asking the operating system
 * ({@code xdg-open}, {@code open} or Windows' URL handler), so it works the
 * same from Swing and JavaFX without either toolkit's desktop services.
 */
public final class Browser {

    private Browser() {
    }

    /** The command that opens {@code url} on this operating system. */
    public static List<String> command(String url) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return List.of("rundll32", "url.dll,FileProtocolHandler", url);
        }
        if (os.contains("mac")) {
            return List.of("open", url);
        }
        return List.of("xdg-open", url);
    }

    /**
     * Asks the system to open {@code url}. Only http and https addresses are
     * opened.
     *
     * @return whether the request was handed to the system
     */
    public static boolean open(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return false;
        }
        try {
            new ProcessBuilder(command(url)).redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
