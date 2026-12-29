package com.dframework.tracker;

import com.dframework.kb.DeckHelp;

/** Tracker Three's online help, the same in every version: {@code help.md}, and the User Guide's chapter on Tracker Three. */
public final class Help {

    /** Both pages, read when they're asked for. */
    public static final DeckHelp DECK = new DeckHelp(TrackerInfo.NAME, Help.class::getResourceAsStream);

    private Help() {
    }
}
