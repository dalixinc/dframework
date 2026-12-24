package com.dframework.substack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;

import org.junit.jupiter.api.Test;

class FeedAddressTest {

    @Test
    void aNameAFullAddressAndAFeedAddressReachTheSameFeed() throws Exception {
        URI feed = URI.create("https://daleman1.substack.com/feed");
        assertThat(FeedAddress.feedUri("daleman1.substack.com")).isEqualTo(feed);
        assertThat(FeedAddress.feedUri("  https://daleman1.substack.com  ")).isEqualTo(feed);
        assertThat(FeedAddress.feedUri("https://daleman1.substack.com/")).isEqualTo(feed);
        assertThat(FeedAddress.feedUri("https://daleman1.substack.com/feed")).isEqualTo(feed);
        assertThat(FeedAddress.feedUri("https://daleman1.substack.com/feed/")).isEqualTo(feed);
        assertThat(FeedAddress.feedUri("HTTPS://DaleMan1.Substack.com")).isEqualTo(feed);
        assertThat(FeedAddress.feedUri("https://daleman1.substack.com/p/schrodingers-money")).isEqualTo(feed);
    }

    @Test
    void aCustomDomainWorksTheSameWay() throws Exception {
        assertThat(FeedAddress.feedUri("www.astralcodexten.com"))
                .isEqualTo(URI.create("https://www.astralcodexten.com/feed"));
        assertThat(FeedAddress.feedUri("http://localhost.example:8080/feed"))
                .isEqualTo(URI.create("http://localhost.example:8080/feed"));
    }

    @Test
    void refusesWhatIsntAWebAddress() {
        assertThatThrownBy(() -> FeedAddress.feedUri("  ")).hasMessageContaining("Type a publication's address");
        assertThatThrownBy(() -> FeedAddress.feedUri("daleman1")).hasMessageContaining("isn't a web address");
        assertThatThrownBy(() -> FeedAddress.feedUri("ftp://daleman1.substack.com"))
                .hasMessage("A feed's address starts with https://, not ftp://.");
        assertThatThrownBy(() -> FeedAddress.feedUri("https://bad host.com")).hasMessageContaining("isn't a web address");
    }
}
