package com.dframework.learning;

import com.dframework.learning.Exercise.Level;
import java.util.List;
import java.util.Optional;

/**
 * Practising one part's exercises. Nothing is locked, and nothing is scored. The first wrong answer gets a hint, and the next one
 * is told why it's wrong, and the answer.
 */
public final class Practice {

    private static final String NOT_YET = "Not yet. ";

    /**
     * What a lesson makes of an answer.
     *
     * @param right   whether it's right
     * @param because what's wrong with it, or empty
     * @param counts  false if it isn't an answer at all, such as letters for a number
     */
    public record Verdict(boolean right, String because, boolean counts) {

        public static final Verdict RIGHT = new Verdict(true, "", true);

        public static Verdict wrong(String because) {
            return new Verdict(false, because, true);
        }

        public static Verdict unread(String problem) {
            return new Verdict(false, problem, false);
        }
    }

    private final List<Exercise> all;
    private Exercise now;
    private String typed = "";
    private String reply = "";
    private int tries;

    public Practice(List<Exercise> all) {
        this.all = List.copyOf(all);
    }

    /** Starts this level's first exercise, or, if one of that level is shown, goes on to its next. */
    public Exercise pick(Level level) {
        List<Exercise> these = all.stream().filter(each -> each.level() == level).toList();
        now = these.get(now != null && now.level() == level ? (these.indexOf(now) + 1) % these.size() : 0);
        typed = "";
        changed();
        return now;
    }

    public Optional<Exercise> now() {
        return Optional.ofNullable(now);
    }

    /** Puts the exercise away. */
    public void stop() {
        now = null;
        typed = "";
        changed();
    }

    /** Such as "2 of 3", or empty. */
    public String count() {
        if (now == null) {
            return "";
        }
        List<Exercise> these = all.stream().filter(each -> each.level() == now.level()).toList();
        return these.indexOf(now) + 1 + " of " + these.size();
    }

    public String typed() {
        return typed;
    }

    public void type(String text) {
        if (!text.equals(typed)) {
            typed = text;
            reply = "";
        }
    }

    /** The picture has changed, so what was said about it no longer holds. A second wrong answer still gets the reason. */
    public void moved() {
        reply = "";
    }

    private void changed() {
        reply = "";
        tries = 0;
    }

    /** What to say, or empty. */
    public String reply() {
        return reply;
    }

    public void check(Verdict verdict) {
        if (now == null) {
            return;
        }
        if (verdict.right()) {
            reply = now.yes();
            tries = 0;
        } else if (!verdict.counts()) {
            reply = verdict.because();
        } else {
            tries++;
            reply = tries == 1 ? NOT_YET + now.hint() : (verdict.because() + " " + now.why()).strip();
        }
    }

    /** A number typed as an answer, compared exactly. */
    public static Verdict number(Exercise exercise, String typed, String unread) {
        String digits = typed.strip().replace(",", "").replace('\u2212', '-');
        if (!digits.matches("[+-]?\\d{1,200}")) {
            return Verdict.unread(unread);
        }
        java.math.BigInteger given = new java.math.BigInteger(digits);
        return given.equals(new java.math.BigInteger(exercise.wanted())) ? Verdict.RIGHT : Verdict.wrong(exercise.wrong().getOrDefault(given.toString(), "It isn't " + given + "."));
    }
}
