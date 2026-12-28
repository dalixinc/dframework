package com.dframework.dpaint;

import java.util.ArrayList;
import java.util.List;

/**
 * How fast an animation is to be, and how often it's played.
 *
 * @param seconds how long this frame is shown
 * @param every   whether every other frame is shown for as long
 * @param percent how fast to play all of it, compared with now: 200 is twice as fast
 * @param forever whether it repeats for ever
 * @param times   how often it repeats after the first time, if that isn't for ever
 */
public record Timing(double seconds, boolean every, int percent, boolean forever, int times) {

    /** The shortest time a GIF's frame can be shown for. Browsers slow down anything shorter. */
    public static final double SHORTEST = 0.02;
    /** The longest time a GIF's frame can be shown for. */
    public static final double LONGEST = 655.35;
    public static final int SLOWEST = 10;
    public static final int FASTEST = 1000;
    /** The most times a GIF can say it repeats. */
    public static final int MOST_TIMES = 65_535;
    /** How long a new frame is shown, in hundredths of a second. */
    static final int USUAL = 10;

    public Timing {
        seconds = Double.isNaN(seconds) ? SHORTEST : Math.clamp(seconds, SHORTEST, LONGEST);
        percent = Math.clamp(percent, SLOWEST, FASTEST);
        times = Math.clamp(times, 0, MOST_TIMES);
    }

    /** What it is now, for this frame. */
    public static Timing of(Picture picture, int frame) {
        return new Timing(picture.milliseconds(frame) / 1000.0, false, 100, picture.loops() == 0, Math.max(0, picture.loops()));
    }

    /** The picture with this. A time that isn't changed stays just as its file had it. */
    Picture on(Picture picture, int frame) {
        int chosen = (int) Math.round(seconds * 100);
        List<Integer> times = new ArrayList<>(picture.delays());
        for (int i = 0; i < times.size(); i++) {
            int now = picture.milliseconds(i) / 10;
            int wanted = every || i == frame ? chosen : now;
            if (percent != 100) {
                wanted = (int) Math.clamp(Math.round(wanted * 100.0 / percent), Math.round(SHORTEST * 100), Math.round(LONGEST * 100));
            }
            if (wanted != now) {
                times.set(i, wanted);
            }
        }
        return picture.withTiming(times, forever ? 0 : this.times == 0 ? Gif.ONCE : this.times);
    }
}
