package com.dframework.processor;

import java.net.URL;

import com.dframework.core.icon.DIcons;

/** What How a Processor Works' Swing and JavaFX plugins share, so they present it identically. */
public final class ProcessorInfo {

    /** The plugin id in both toolkits. */
    public static final String ID = "com.dframework.processor";

    /** The name on the Outlook bar. */
    public static final String NAME = "How a Processor Works";

    /** The Outlook bar group it's listed under, with the other tutorials. */
    public static final String CATEGORY = "Tutorials";

    /** After General Relativity in its group. */
    public static final int ORDER = 5;

    public static final String DESCRIPTION = "A visual tutorial of how a processor carries out a program: step "
            + "through fetch, decode and execute, and watch memory, the registers and the program counter change.";

    /** Its picture among DFramework's icons: the processor. */
    public static final String ICON_ID = "cpu";

    private ProcessorInfo() {
    }

    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
