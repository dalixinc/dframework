package com.dframework.tracker.page;

import java.util.Map;
import net.sf.jasperreports.engine.JasperPrint;

/**
 * What came of an action: a message, and perhaps a report to show or another screen to open. The view always
 * refreshes the page afterwards.
 *
 * @param message what to tell the person, or {@code ""}
 * @param tone    how it's said
 * @param report  a report to show, or {@code null}
 * @param open    a screen to open, or {@code null}
 */
public record Outcome(String message, Tone tone, JasperPrint report, Open open) {

    /** How a message is said. */
    public enum Tone {
        INFO, SUCCESS, WARNING, ERROR
    }

    /**
     * Opens another screen's Cartridge.
     *
     * @param pluginId its Cartridge's id
     * @param request  what to open in it, such as {@code {"call": 12}}
     */
    public record Open(String pluginId, Map<String, Object> request) {
        public Open {
            request = Map.copyOf(request);
        }
    }

    public static final Outcome NOTHING = new Outcome("", Tone.INFO, null, null);

    public static Outcome done(String message) {
        return new Outcome(message, Tone.SUCCESS, null, null);
    }

    public static Outcome info(String message) {
        return new Outcome(message, Tone.INFO, null, null);
    }

    public static Outcome problem(String message) {
        return new Outcome(message, Tone.WARNING, null, null);
    }

    public static Outcome failed(String message) {
        return new Outcome(message, Tone.ERROR, null, null);
    }

    public static Outcome report(JasperPrint print, String message) {
        return new Outcome(message, Tone.INFO, print, null);
    }

    public static Outcome open(String pluginId, Map<String, Object> request) {
        return new Outcome("", Tone.INFO, null, new Open(pluginId, request));
    }
}
