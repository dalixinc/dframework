package com.dframework.substack;

import java.net.URI;
import java.util.List;

/**
 * A publication's feed, as read.
 *
 * @param uri   the feed's address
 * @param name  the publication's name, from the feed's title
 * @param link  the publication's site
 * @param posts its posts, in the feed's order
 */
public record Feed(URI uri, String name, String link, List<Post> posts) {

    public Feed {
        posts = List.copyOf(posts);
    }
}
