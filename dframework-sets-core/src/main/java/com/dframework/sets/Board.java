package com.dframework.sets;

import com.dframework.learning.LessonBoard;
import com.dframework.learning.LessonFile;
import com.dframework.relativity.RelativityBackground;
import java.util.List;

/** One part of Sets and Numbers. */
public abstract class Board extends LessonBoard {

    /** Every word of the lesson. */
    public static final LessonFile WORDS = LessonFile.of(Board.class.getResourceAsStream("lesson.txt"));

    Board(int part) {
        super(WORDS, part);
    }

    /** The parts, in order. */
    public static List<LessonBoard> all() {
        return List.of(new SetBoard(), new VennBoard(), new CountBoard(), new FractionBoard(), new RealBoard(), new EquationBoard(), new PlaneBoard(),
                new InfinityBoard());
    }

    /** How it works. */
    public static List<RelativityBackground.Section> background() {
        return RelativityBackground.parse(LessonFile.read(Board.class.getResourceAsStream("background.txt")));
    }
}
