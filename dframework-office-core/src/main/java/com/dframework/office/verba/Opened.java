package com.dframework.office.verba;

import java.util.List;

/**
 * A document from a file.
 *
 * @param text how the plain text was written, so that it's saved the same way. For any other kind it's how a new one is
 * @param lost what was in the file that isn't in the document. Ask before saving over the file if there's anything
 */
public record Opened(Doc doc, DocFile.Kind kind, TextForm text, List<Lost> lost) {

    public Opened {
        lost = List.copyOf(lost);
    }
}
