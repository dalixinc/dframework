package com.dframework.dpaint;

import java.awt.image.BufferedImage;
import java.util.List;

/**
 * One of the sheets a picture is made of, each lying on the one before. All its pictures are as large as the whole picture,
 * and are {@link BufferedImage#TYPE_INT_ARGB}.
 *
 * @param opacity  how solid it is, as a percentage: 0 can't be seen
 * @param paper    whether rubbing it out leaves white, as on paper, rather than nothing
 * @param pictures one, which is there in every frame, or as many as the picture has frames
 */
public record Layer(String name, boolean visible, int opacity, boolean paper, List<BufferedImage> pictures) {

    /** The longest name. */
    static final int LONGEST_NAME = 60;

    public Layer {
        String tidy = name == null ? "" : name.replaceAll("\\p{Cntrl}", " ").strip();
        name = tidy.isEmpty() ? "Layer" : tidy.substring(0, tidy.offsetByCodePoints(0,
                Math.min(LONGEST_NAME, tidy.codePointCount(0, tidy.length()))));
        opacity = Math.clamp(opacity, 0, 100);
        pictures = List.copyOf(pictures);
    }

    /** What it is in this frame. */
    BufferedImage picture(int frame) {
        return pictures.get(isAnimated() ? frame : 0);
    }

    /** Whether it's different in each frame. */
    public boolean isAnimated() {
        return pictures.size() > 1;
    }

    /** Whether it's seen just as it is. */
    boolean isPlain() {
        return visible && opacity == 100;
    }

    Layer withName(String chosen) {
        return new Layer(chosen, visible, opacity, paper, pictures);
    }

    Layer withVisible(boolean chosen) {
        return new Layer(name, chosen, opacity, paper, pictures);
    }

    Layer withOpacity(int chosen) {
        return new Layer(name, visible, chosen, paper, pictures);
    }

    Layer withPictures(List<BufferedImage> chosen) {
        return new Layer(name, visible, opacity, paper, chosen);
    }
}
