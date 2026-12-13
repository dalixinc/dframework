package com.dframework.os;

/**
 * One fact about the computer.
 *
 * @param name      what it's about, such as "Memory"
 * @param iconId    the flat icon beside it (DIcons)
 * @param value     the fact, or, if it isn't available, why not
 * @param check     a command to type to see it for yourself
 * @param available whether {@code value} is the fact rather than the reason it's missing
 */
public record Fact(String name, String iconId, String value, String check, boolean available) {

    /** What to show: the value, or "Not available" and the reason. */
    public String text() {
        return available ? value : "Not available: " + value;
    }
}
