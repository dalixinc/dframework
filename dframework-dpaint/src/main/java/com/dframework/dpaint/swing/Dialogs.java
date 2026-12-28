package com.dframework.dpaint.swing;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Words;
import java.nio.file.Path;
import java.util.function.Consumer;

/** What the screen has to ask. Tests answer in place of a person. */
interface Dialogs {

    /** What the Effects menu says. */
    String FILTERS = "Filters, Blur and Pixelate\u2026";
    /** What the Effects menu says. */
    String SHADOW = "Drop Shadow\u2026";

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

    /** Words to put on the picture, starting with how the last ones looked, or {@code null}. Shows them as they're typed. */
    Words words(Words last, Consumer<Words> show);

    /**
     * Shows each shadow that's tried. {@code part} is whether it's for the selected part, rather than the layer. Answers as
     * {@link #filters} does.
     */
    Boolean shadow(Shadow last, boolean part, boolean animated, Consumer<Shadow> show);

    /** Two colours, which way they blend, and what they fill, or {@code null}. {@code part} is whether a part is selected. */
    Gradient gradient(Gradient last, boolean part);

    /** Any other colour, or {@code null}. */
    Integer colour(int now);

    void say(String title, String words);

    void problem(String title, String why);
}
