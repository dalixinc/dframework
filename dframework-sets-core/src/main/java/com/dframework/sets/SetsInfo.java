package com.dframework.sets;

import com.dframework.learning.Lesson;
import com.dframework.learning.Lesson.Subject;
import com.dframework.learning.LessonInfo;

/** What Sets and Numbers is called, and where it comes: the first lesson in mathematics. */
public final class SetsInfo {

    public static final String ID = "com.dframework.sets";

    /** Its icon is one that DFramework already has, until this lesson has its own. */
    public static final LessonInfo LESSON = new LessonInfo(ID, "Sets and Numbers", new Lesson(Subject.MATHEMATICS, 1), "packages",
            "Mathematics, lesson 1: what a set is, and the numbers from counting to complex, and how big infinity is, with things to drag, and exercises.",
            Board.WORDS, Board::all, Board::background);

    private SetsInfo() {
    }
}
