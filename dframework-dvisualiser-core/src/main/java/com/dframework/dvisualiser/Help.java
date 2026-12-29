package com.dframework.dvisualiser;

import com.dframework.kb.DeckHelp;

/** DVisualiser's online help, the same in every version: {@code help.md}, and the User Guide's chapter on DVisualiser. */
public final class Help {

    /** Both pages, read when they're asked for. */
    public static final DeckHelp DECK = new DeckHelp(DVisualiserInfo.NAME, Help.class::getResourceAsStream);

    private Help() {
    }
}
