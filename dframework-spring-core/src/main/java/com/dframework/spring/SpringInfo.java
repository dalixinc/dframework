package com.dframework.spring;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/** What Spring and Spring Boot's Swing and JavaFX plugins share, so they present it identically. */
public final class SpringInfo {

    /** The plugin id in both toolkits. */
    public static final String ID = "com.dframework.spring";

    /** The name on the Outlook bar. */
    public static final String NAME = "Spring and Spring Boot";

    /** The Outlook bar group it's listed under, with Special Relativity and Escape Velocity. */
    public static final String CATEGORY = "Tutorials";

    /** After Escape Velocity in its group. */
    public static final int ORDER = 2;

    public static final String DESCRIPTION = "A visual tutorial of Spring, Spring Boot and Spring Cloud Data Flow: "
            + "step through a web request, a Spring Boot application, a stream and a task.";

    /** Its picture among DFramework's icons: services, until Erin draws one of its own. */
    public static final String ICON_ID = "services";

    private SpringInfo() {
    }

    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
