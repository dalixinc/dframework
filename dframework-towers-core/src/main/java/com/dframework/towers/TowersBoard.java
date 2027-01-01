package com.dframework.towers;

import com.dframework.learning.Exercise;
import com.dframework.learning.Fraction;
import com.dframework.learning.LessonFile;
import com.dframework.learning.ViewsBoard;

/** One part of Adding to Towers. */
abstract class TowersBoard extends ViewsBoard {

    static final LessonFile WORDS = TowersInfo.WORDS;

    TowersBoard(int part, String... views) {
        super(WORDS, part, views);
    }

    /** An exercise that's done in the picture only makes sense in the view it starts with. */
    @Override
    protected final boolean keepsView() {
        return practice().now().map(Exercise::typed).map(typed -> !typed).orElse(false);
    }

    /** With a proper minus sign. */
    static String signed(int number) {
        return Fraction.of(number).toString();
    }

    static int within(int least, int number, int most) {
        return Math.max(least, Math.min(most, number));
    }

    /** Such as "1 step" or "3 steps". */
    static String count(String name, int many, Object... with) {
        Object[] all = new Object[with.length + 1];
        all[0] = signed(many);
        System.arraycopy(with, 0, all, 1, with.length);
        return WORDS.say(many == 1 ? name + " 1" : name, all);
    }
}
