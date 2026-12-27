package com.dframework.dpaint.fx;

import javafx.application.Application;

/**
 * Starts {@link DPaintFxApp}. JavaFX won't start an Application named as the main class from the class path, where
 * DPaint runs, so this plain class starts it.
 */
public final class DPaintFx {

    private DPaintFx() {
    }

    public static void main(String[] args) {
        // The engine reads and scales pictures with java.awt, which must not start a second user interface beside JavaFX's.
        System.setProperty("java.awt.headless", "true");
        Application.launch(DPaintFxApp.class, args);
    }
}
