package com.dframework.dpaint.swing;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Words;
import java.nio.file.Path;
import java.util.function.Consumer;

/** What the screen has to ask. Tests answer in place of a person. */
interface Dialogs {

    /** What to do with a picture that isn't saved. */
    enum Unsaved { SAVE, DISCARD, CANCEL }

    /** The file to open, or {@code null}. */
    Path open();

    /** Where to save it, whose name says what kind it is, or {@code null}. */
    Path saveAs(Document document);

    Unsaved unsaved(String name);

    /** Whether to make the picture larger, so that what's pasted fits, or {@code null} not to paste it. */
    Boolean grow(String question);

    /** Changes the size, or answers false to leave things as they are. */
    boolean size(String title, NewSize size, boolean scaling);

    /**
     * Shows each filter that's tried. Answers whether to keep the last on every frame, or only on this one, or {@code null}
     * to keep none.
     */
    Boolean filters(boolean animated, Consumer<Filters> show);

    /** How fast the animation is to be, and how often it's played, or {@code null} to leave it. */
    Timing timing(Timing now, boolean several);

    /** Words to put on the picture, starting with how the last ones looked, or {@code null}. */
    Words words(Words last);

    /** Two colours, which way they blend, and what they fill, or {@code null}. {@code part} is whether a part is selected. */
    Gradient gradient(Gradient last, boolean part);

    /** Any other colour, or {@code null}. */
    Integer colour(int now);

    void say(String title, String words);

    void problem(String title, String why);
}
