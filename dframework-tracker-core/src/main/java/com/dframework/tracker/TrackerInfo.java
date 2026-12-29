package com.dframework.tracker;

import com.dframework.core.DFramework;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnPrograms;

/** Tracker Three's names, and its Cartridges' ids, shared by the Swing and JavaFX Cartridges. */
public final class TrackerInfo {

    /** The application's name. */
    public static final String NAME = "Tracker Three";
    /** Who built it. */
    public static final String BUILT_BY = "Image 7 Synthetics";
    /** The old program it rebuilds. */
    public static final String REBUILDS = "Tracker Two";
    /** The App Deck's file name, beside the Cartridges. */
    public static final String DECK_FILE = "tracker-three.json";
    /** The Image 7 Synthetics logo, as a resource beside this class. */
    public static final String LOGO = "image7-synthetics-logo.png";
    /** Its own icon, one of DFramework's. */
    public static final String ICON = "tracker";
    /** The group the Cartridges are listed under, outside the App Deck. */
    public static final String CATEGORY = "Tracker Three";

    /** Every Cartridge's id starts with this, then its screen's key, such as {@code com.dframework.tracker.log-call}. */
    public static final String ID_PREFIX = "com.dframework.tracker.";

    /** The Outlook bar's group for its export, which needs {@link AccessFlag#ADMIN_BAR}, as the group's screens do. */
    public static final String ADMIN = "Admin";

    /** What an export starts, and where its web version is. */
    public static final OwnProgram PROGRAM = OwnPrograms.TRACKER_THREE;

    private TrackerInfo() {
    }

    /** Such as "Tracker Three 4.4.25". */
    public static String nameAndVersion() {
        return NAME + " " + DFramework.version();
    }

    /** What About Tracker Three says, under the logo. */
    public static String about() {
        return nameAndVersion() + "\n\nBuilt by " + BUILT_BY + ".\n\n"
                + "A rebuild in Java of " + REBUILDS + ", the call tracker first written in Visual Basic 6, "
                + "as an App Deck of Cartridges.\n\nMade with " + DFramework.nameAndVersion() + ". Java "
                + Runtime.version() + ".";
    }
}
