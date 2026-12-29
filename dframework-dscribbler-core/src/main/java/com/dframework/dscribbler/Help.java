package com.dframework.dscribbler;

import com.dframework.kb.DeckHelp;

/** DScribbler's online help, the same in every version: {@code help.md}, and the User Guide's chapter on DScribbler. */
public final class Help {

    /** Both pages, read when they're asked for. */
    public static final DeckHelp DECK = new DeckHelp(DScribblerInfo.NAME, Help.class::getResourceAsStream);

    private Help() {
    }
}
