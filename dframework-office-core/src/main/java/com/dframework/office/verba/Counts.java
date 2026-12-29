package com.dframework.office.verba;

/** How much there is in a document. Pictures aren't counted. */
public record Counts(int words, int characters, int withoutSpaces, int paragraphs) {

    /** A paragraph with nothing in it isn't counted. */
    public static Counts of(Doc doc) {
        int words = 0;
        int characters = 0;
        int solid = 0;
        int paragraphs = 0;
        for (Paragraph paragraph : doc.paragraphs()) {
            String text = paragraph.text();
            boolean inWord = false;
            boolean any = false;
            for (int i = 0; i < text.length(); i += Character.charCount(text.codePointAt(i))) {
                int c = text.codePointAt(i);
                if (c == Run.PICTURE || c == Run.LINE) {
                    inWord = false;
                    continue;
                }
                characters++;
                if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                    inWord = false;
                    continue;
                }
                solid++;
                any = true;
                if (!inWord && Character.isLetterOrDigit(c)) {   // a dash on its own isn't a word
                    words++;
                    inWord = true;
                }
            }
            paragraphs += any ? 1 : 0;
        }
        return new Counts(words, characters, solid, paragraphs);
    }
}
