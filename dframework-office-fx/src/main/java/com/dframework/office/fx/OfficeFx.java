package com.dframework.office.fx;

import javafx.application.Application;

/**
 * Starts {@link OfficeFxApp}. JavaFX won't start an Application named as the main class from the class path, where
 * Office runs, so this plain class starts it.
 */
public final class OfficeFx {

    private OfficeFx() {
    }

    public static void main(String[] args) {
        // The engine reads and scales pictures with java.awt, which must not start a second user interface beside JavaFX's.
        System.setProperty("java.awt.headless", "true");
        Application.launch(OfficeFxApp.class, args);
    }
}
