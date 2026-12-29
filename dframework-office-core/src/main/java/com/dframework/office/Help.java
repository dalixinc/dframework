package com.dframework.office;

import com.dframework.kb.DeckHelp;

/** Office's online help, the same in every version: {@code help.md}, and the User Guide's chapter on Office. */
public final class Help {

    /** Both pages, read when they're asked for. */
    public static final DeckHelp DECK = new DeckHelp(OfficeInfo.NAME, Help.class::getResourceAsStream);
    /** What the help's button says it does. */
    public static final String HINT = "How to write, format and save a document (F1)";

    private Help() {
    }
}
