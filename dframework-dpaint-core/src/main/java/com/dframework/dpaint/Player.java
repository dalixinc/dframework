package com.dframework.dpaint;

/** Which frame comes next while an animation is played, as often as it's to be played. */
public final class Player {

    private final Studio studio;
    private int repeated;

    public Player(Studio studio) {
        this.studio = studio;
    }

    /** Which frame to begin with: the one that's seen, or the first if nothing comes after that. */
    public int start() {
        repeated = 0;
        boolean ended = studio.frame() == studio.picture().frames() - 1 && studio.picture().loops() != 0;
        return ended ? 0 : studio.frame();
    }

    /** The next frame, or -1 if it has been played as often as it's to be. */
    public int next() {
        if (studio.frame() < studio.picture().frames() - 1) {
            return studio.frame() + 1;
        }
        int loops = studio.picture().loops();
        return loops == 0 || repeated++ < loops ? 0 : -1;
    }
}
