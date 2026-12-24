package com.dframework.substack;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * Turns what the reader types into a publication's feed address. {@code daleman1.substack.com},
 * {@code https://daleman1.substack.com}, {@code https://daleman1.substack.com/p/a-post} and
 * {@code https://daleman1.substack.com/feed} all become {@code https://daleman1.substack.com/feed}; a custom domain,
 * such as {@code www.astralcodexten.com}, works the same way.
 */
public final class FeedAddress {

    private FeedAddress() {
    }

    /**
     * The feed address for {@code typed}: https unless http was typed, the host in small letters, and the path
     * {@code /feed}. A path that already ends in {@code /feed} is kept; any other path (a post's, say) is dropped,
     * because a publication's feed is at the top of its site.
     *
     * @throws FeedProblem if it isn't a web address
     */
    public static URI feedUri(String typed) throws FeedProblem {
        String t = typed == null ? "" : typed.strip();
        if (t.isEmpty()) {
            throw new FeedProblem("Type a publication's address, such as daleman1.substack.com.");
        }
        if (!t.contains("://")) {
            t = "https://" + t;
        }
        URI u;
        try {
            u = new URI(t);
        } catch (URISyntaxException e) {
            throw new FeedProblem("\"" + typed.strip() + "\" isn't a web address. Try one such as daleman1.substack.com.");
        }
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("https") && !scheme.equals("http")) {
            throw new FeedProblem("A feed's address starts with https://, not " + scheme + "://.");
        }
        String host = u.getHost();
        if (host == null || !host.contains(".")) {
            throw new FeedProblem("\"" + typed.strip() + "\" isn't a web address. Try one such as daleman1.substack.com.");
        }
        String path = u.getPath() == null ? "" : u.getPath();
        while (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        String feedPath = path.endsWith("/feed") ? path : "/feed";
        try {
            return new URI(scheme, null, host.toLowerCase(Locale.ROOT), u.getPort(), feedPath, null, null);
        } catch (URISyntaxException e) {
            throw new FeedProblem("\"" + typed.strip() + "\" isn't a web address.", e);
        }
    }
}
