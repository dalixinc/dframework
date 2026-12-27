package com.dframework.dscribbler.fx;

import javafx.application.Application;

/**
 * Starts {@link DScribblerFxApp}. JavaFX won't start an Application named as the main class from the class path, where
 * DScribbler runs, so this plain class starts it.
 */
public final class DScribblerFx {

    private DScribblerFx() {
    }

    public static void main(String[] args) {
        Application.launch(DScribblerFxApp.class, args);
    }
}
