package com.dframework.substack;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * One post from a publication's feed.
 *
 * @param feed            the feed it came from, which names its publication
 * @param publication     the publication's name, from the feed
 * @param title           its title
 * @param link            its page on the web
 * @param author          who wrote it, or empty
 * @param published       when, or empty if the feed didn't say in a form that could be read
 * @param subtitle        the feed's short description, which is only a subtitle
 * @param text            the post as readable text, from {@code content:encoded}
 * @param partial         whether the feed gave only part of it (a paid post's opening, say)
 */
public record Post(URI feed, String publication, String title, String link, String author,
        Optional<Instant> published, String subtitle, String text, boolean partial) {

    /** Whether {@code subject} is in its title or its text, capitals ignored. A blank subject matches every post. */
    public boolean matches(String subject) {
        String s = subject == null ? "" : subject.strip().toLowerCase(Locale.ROOT);
        return s.isEmpty() || title.toLowerCase(Locale.ROOT).contains(s) || text.toLowerCase(Locale.ROOT).contains(s);
    }
}
