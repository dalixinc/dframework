package com.dframework.tracker.page;

/**
 * A column in a table.
 *
 * @param key   the key of the row's value it shows
 * @param title its heading
 * @param width about how many characters wide it should be
 */
public record Column(String key, String title, int width) {
}
