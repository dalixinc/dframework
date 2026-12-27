package com.dframework.dvisualiser.fx;

import javafx.application.Application;

/**
 * Starts {@link DVisualiserFxApp}. JavaFX won't start an Application named as the main class from the class path, where
 * DVisualiser runs, so this plain class starts it.
 */
public final class DVisualiserFx {

    private DVisualiserFx() {
    }

    public static void main(String[] args) {
        Application.launch(DVisualiserFxApp.class, args);
    }
}
