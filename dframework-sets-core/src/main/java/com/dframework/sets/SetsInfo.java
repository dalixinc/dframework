package com.dframework.sets;

import com.dframework.core.icon.DIcons;
import com.dframework.learning.Lesson;
import com.dframework.learning.Lesson.Subject;
import java.net.URL;

/** What Sets and Numbers is called, and where it comes. */
public final class SetsInfo {

    public static final String ID = "com.dframework.sets";
    public static final String NAME = "Sets and Numbers";
    /** The first lesson in mathematics. */
    public static final Lesson LESSON = new Lesson(Subject.MATHEMATICS, 1);
    public static final String CATEGORY = Lesson.GROUP;
    /** An icon that DFramework already has, until this lesson has its own. */
    public static final String ICON_ID = "packages";
    public static final String DESCRIPTION = "Mathematics, lesson 1: what a set is, and the numbers from counting to complex, and how big infinity is, with things to drag, and exercises.";
    public static final String BACKGROUND_TITLE = "How sets and numbers work";

    private SetsInfo() {
    }

    public static URL iconUrl() {
        return DIcons.spectrum(ICON_ID, 32, false).orElseThrow();
    }
}
