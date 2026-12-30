package com.dframework.office.numeri;

/** Which marks go in a number: 1,234.5 or 1.234,5. A formula always has a point, whichever is chosen. */
public enum Marks {
    POINT('.', ','), COMMA(',', '.');

    private final char decimal;
    private final char group;

    Marks(char decimal, char group) {
        this.decimal = decimal;
        this.group = group;
    }

    public char decimal() {
        return decimal;
    }

    public char group() {
        return group;
    }

    /** A number that's written with a point, with this mark in its place. */
    String point(String number) {
        return decimal == '.' ? number : number.replace('.', decimal);
    }
}
