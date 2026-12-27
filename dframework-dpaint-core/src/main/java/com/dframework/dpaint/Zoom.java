package com.dframework.dpaint;

import java.util.List;

/** How large the picture is shown, as a percentage. It changes the view, never the picture. */
public final class Zoom {

    /** The steps that zooming in and out goes through. */
    public static final List<Integer> STEPS = List.of(5, 10, 25, 50, 75, 100, 150, 200, 300, 400, 600, 800, 1200, 1600, 3200);

    private Zoom() {
    }

    /** The next step up, or the largest. */
    public static int in(int percent) {
        return STEPS.stream().filter(step -> step > percent).findFirst().orElse(STEPS.getLast());
    }

    /** The next step down, or the smallest. */
    public static int out(int percent) {
        return STEPS.reversed().stream().filter(step -> step < percent).findFirst().orElse(STEPS.getFirst());
    }

    /** The largest that shows the whole picture in this space, but never larger than life. */
    public static int fit(int width, int height, double spaceWide, double spaceHigh) {
        int percent = (int) Math.floor(100 * Math.min(spaceWide / width, spaceHigh / height));
        return Math.clamp(percent, 1, 100);
    }
}
