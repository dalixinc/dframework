package com.dframework.dscribbler;

/**
 * A page that a search found.
 *
 * @param page  the page
 * @param where its notebook and section, such as "My notebook › Ideas"
 * @param extract the words around the first match in its text, or its first words
 */
public record Hit(Page page, String where, String extract) {
}
