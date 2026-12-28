package com.dframework.dpaint;

/**
 * The size being typed for Scale, in pixels or as a percentage, with the other side kept in proportion or not. A side
 * typed as a percentage is a percentage of the picture's own.
 */
public final class NewSize {

    private final int wasWide;
    private final int wasHigh;
    private double width;
    private double height;
    private boolean percent;
    private boolean kept = true;
    private boolean animation;

    /** For a picture this large. */
    public NewSize(int width, int height) {
        wasWide = width;
        wasHigh = height;
        this.width = width;
        this.height = height;
    }

    /** The width in pixels, or as a percentage, whichever is being typed. */
    public double width() {
        return percent ? tidy(100 * width / wasWide) : pixelsWide();
    }

    /** The height in pixels, or as a percentage, whichever is being typed. */
    public double height() {
        return percent ? tidy(100 * height / wasHigh) : pixelsHigh();
    }

    public void setWidth(double typed) {
        width = percent ? typed * wasWide / 100 : typed;
        if (kept) {
            height = width * wasHigh / wasWide;
        }
    }

    public void setHeight(double typed) {
        height = percent ? typed * wasHigh / 100 : typed;
        if (kept) {
            width = height * wasWide / wasHigh;
        }
    }

    /** Whether the sides are typed as percentages. */
    public boolean isPercent() {
        return percent;
    }

    public void setPercent(boolean asPercent) {
        percent = asPercent;
    }

    /** Whether the proportions are kept. */
    public boolean isKept() {
        return kept;
    }

    /** Keeps the proportions from now on, starting from the width, or doesn't. */
    public void setKept(boolean keep) {
        kept = keep;
        if (keep) {
            height = width * wasHigh / wasWide;
        }
    }

    /** Whether a new picture is to be an animation. */
    public boolean isAnimation() {
        return animation;
    }

    public void setAnimation(boolean animated) {
        animation = animated;
    }

    public int pixelsWide() {
        return pixels(width);
    }

    public int pixelsHigh() {
        return pixels(height);
    }

    /** Never less than one pixel, so that a long thin picture can be made small. */
    private static int pixels(double side) {
        return side <= 0 ? 0 : (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(side)));
    }

    private static double tidy(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
