package com.dframework.substack;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import com.dframework.core.DFramework;

/**
 * Fetches public feeds over the web with the JDK's {@code HttpClient}: GET only, redirects followed, no cookies and
 * no sign-in. It waits {@value #TIMEOUT_SECONDS} seconds at most, and reads {@value #LIMIT_MB} MB at most.
 */
public final class HttpFeedSource implements FeedSource {

    public static final int TIMEOUT_SECONDS = 15;
    public static final int LIMIT_MB = 10;

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(TIMEOUT_SECONDS))
            .build();

    public HttpFeedSource() {
    }

    @Override
    public byte[] fetch(URI feed) throws FeedProblem {
        HttpRequest request = HttpRequest.newBuilder(feed)
                .timeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                .header("User-Agent", "DFramework-Substack-RSS-reader/" + DFramework.version())
                .header("Accept", "application/rss+xml, application/xml;q=0.9, */*;q=0.5")
                .GET()
                .build();
        HttpResponse<InputStream> answer;
        try {
            answer = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (HttpTimeoutException e) {
            throw new FeedProblem(feed.getHost() + " didn't answer within " + TIMEOUT_SECONDS + " seconds.", e);
        } catch (IOException e) {
            throw new FeedProblem("Couldn't reach " + feed.getHost() + ". Is this computer online?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FeedProblem("Stopped before " + feed.getHost() + " answered.", e);
        }
        try (InputStream in = answer.body()) {
            int status = answer.statusCode();
            if (status == 404 || status == 410) {
                throw new FeedProblem("Nothing is published at " + feed + " (" + status
                        + "). Check the publication's address.");
            }
            if (status != 200) {
                throw new FeedProblem(feed + " answered " + status + ", not a feed.");
            }
            byte[] bytes = in.readNBytes(LIMIT_MB * 1024 * 1024 + 1);
            if (bytes.length > LIMIT_MB * 1024 * 1024) {
                throw new FeedProblem(feed + " is longer than " + LIMIT_MB + " MB, which is more than a feed should be.");
            }
            return bytes;
        } catch (IOException e) {
            throw new FeedProblem(feed.getHost() + " stopped answering part of the way through.", e);
        }
    }
}
