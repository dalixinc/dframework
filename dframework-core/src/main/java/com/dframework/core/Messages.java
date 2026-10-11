package com.dframework.core;

import java.util.ResourceBundle;

/**
 * DFramework's localised text, such as validation messages and close
 * confirmations, shared by the Swing and JavaFX libraries.
 */
public final class Messages {

    private static final String BUNDLE = "com.dframework.core.messages";

    private Messages() {
    }

    /**
     * Looks up a message from DFramework's resource bundle.
     *
     * @param key message key, e.g. {@code "validation.required"}
     * @return the message for the default locale
     */
    public static String message(String key) {
        return ResourceBundle.getBundle(BUNDLE).getString(key);
    }
}
