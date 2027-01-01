package com.dframework.towers;

import com.dframework.learning.Lesson;
import com.dframework.learning.Lesson.Subject;
import com.dframework.learning.LessonBoard;
import com.dframework.learning.LessonFile;
import com.dframework.learning.LessonInfo;
import com.dframework.relativity.RelativityBackground;
import java.util.List;

/** What Adding to Towers is called, and where it comes: the second lesson in mathematics. */
public final class TowersInfo {

    public static final String ID = "com.dframework.towers";

    /** Every word of the lesson. */
    static final LessonFile WORDS = LessonFile.of(TowersInfo.class.getResourceAsStream("lesson.txt"));

    /** Its icon is one that DFramework already has, until this lesson has its own. */
    public static final LessonInfo LESSON = new LessonInfo(ID, "Adding to Towers", new Lesson(Subject.MATHEMATICS, 2), "packages",
            "Mathematics, lesson 2: adding, multiplying, powers, towers of powers, and the ladder they make, with things to drag, and exercises.",
            WORDS, TowersInfo::boards, TowersInfo::background);

    private TowersInfo() {
    }

    /** The parts, in order. */
    private static List<LessonBoard> boards() {
        return List.of(new AddBoard(), new MultiplyBoard(), new BeyondBoard(), new PowerBoard(), new TowerBoard(), new LadderBoard());
    }

    private static List<RelativityBackground.Section> background() {
        return RelativityBackground.parse(LessonFile.read(TowersInfo.class.getResourceAsStream("background.txt")));
    }
}
