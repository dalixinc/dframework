package com.dframework.office.verba;

import java.util.Set;

/** Something set out on pages, for a printer or a PDF: a document, or a sheet of a workbook. */
public interface Pages {

    /** How many there are. */
    int pages();

    /** The paper, which is the same for all of them. */
    PageSetup paper();

    /** Draws one, counting from 0. */
    void draw(int page, Pen pen);

    /** The characters that no font here has. There's a question mark for each. */
    Set<String> missing();
}
