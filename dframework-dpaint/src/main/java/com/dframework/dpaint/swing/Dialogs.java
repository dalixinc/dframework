package com.dframework.dpaint.swing;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import java.nio.file.Path;

/** What the screen has to ask. Tests answer in place of a person. */
interface Dialogs {

    /** What to do with a picture that isn't saved. */
    enum Unsaved { SAVE, DISCARD, CANCEL }

    /** The file to open, or {@code null}. */
    Path open();

    /** Where to save it, ending in .png or .jpg, or {@code null}. */
    Path saveAs(Document document);

    Unsaved unsaved(String name);

    /** Changes the size, or answers false to leave things as they are. */
    boolean size(String title, NewSize size, boolean scaling);

    /** Any other colour, or {@code null}. */
    Integer colour(int now);

    void say(String title, String words);

    void problem(String title, String why);
}
