package com.dframework.office.numeri;

/** Something that a formula can call. To add one, put it in {@link Functions}. */
public final class Function {

    /** Any number of things. */
    static final int ANY = 255;

    /** What it does with what it's given. */
    interface Work {
        Value of(Given given);
    }

    private final String name;
    private final int least;
    private final int most;
    private final String how;
    private final String what;
    private final Work work;

    Function(String name, int least, int most, String how, String what, Work work) {
        this.name = name;
        this.least = least;
        this.most = most;
        this.how = how;
        this.what = what;
        this.work = work;
    }

    public String name() {
        return name;
    }

    /** The fewest things it's given. */
    public int least() {
        return least;
    }

    /** The most. */
    public int most() {
        return most;
    }

    /** How it's written, such as ROUND(number, places). */
    public String how() {
        return how;
    }

    /** What it does, in a few words. */
    public String what() {
        return what;
    }

    Work work() {
        return work;
    }
}
