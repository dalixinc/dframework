package com.dframework.tracker.fx;

import javafx.application.Application;

/**
 * Starts {@link TrackerThreeFxApp}. JavaFX won't start an Application named as the main class from the class path,
 * where Tracker Three runs, so this plain class starts it.
 */
public final class TrackerThreeFx {

    private TrackerThreeFx() {
    }

    public static void main(String[] args) {
        Application.launch(TrackerThreeFxApp.class, args);
    }
}
