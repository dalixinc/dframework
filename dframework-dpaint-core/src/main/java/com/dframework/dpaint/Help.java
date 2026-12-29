package com.dframework.dpaint;

import com.dframework.kb.DeckHelp;

/** DPaint's online help, the same in every version: {@code help.md}, and the User Guide's chapter on DPaint. */
public final class Help {

    /** Both pages, read when they're asked for. */
    public static final DeckHelp DECK = new DeckHelp(DPaintInfo.NAME, Help.class::getResourceAsStream);
    /** What the help's button says it does. */
    public static final String HINT = "What each tool does, and how to use it (F1)";

    private Help() {
    }
}
