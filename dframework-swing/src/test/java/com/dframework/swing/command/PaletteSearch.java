package com.dframework.swing.command;

import java.util.List;

/** Lets tests in other packages see what a palette would offer. */
public final class PaletteSearch {

    private PaletteSearch() {
    }

    public static List<String> names(DCommandPalette palette, String query) {
        return palette.search(query).stream().map(result -> result.command().name()).toList();
    }
}
