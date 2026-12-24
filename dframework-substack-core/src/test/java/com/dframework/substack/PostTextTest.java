package com.dframework.substack;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PostTextTest {

    @Test
    void paragraphsBecomeLinesAndTagsGo() {
        assertThat(PostText.toText("<p>One <em>two</em>\n three.</p><p>Four<br>five</p>"))
                .isEqualTo("One two three.\n\nFour\nfive");
    }

    @Test
    void dropsWhatCouldRunOrFetchWithItsContents() {
        assertThat(PostText.toText("<p>Before</p><script>alert(1)</script><style>p{}</style>"
                + "<iframe src=\"https://x.invalid\">frame</iframe><button>Share</button><p>After</p>"))
                .isEqualTo("Before\n\nAfter");
        assertThat(PostText.toText("<div class=\"button-wrapper\"><div><a class=\"button\">Share</a></div></div><p>Kept</p>"))
                .isEqualTo("Kept");
    }

    @Test
    void decodesEntities() {
        assertThat(PostText.decode("a &amp; b &lt;c&gt; &#8217; &#x2014; &nbsp; &unknown; & alone"))
                .isEqualTo("a & b <c> \u2019 \u2014 \u00a0 &unknown; & alone");
    }

    @Test
    void aLoneLessThanIsText() {
        assertThat(PostText.toText("<p>3 < 4, and 5 > 4</p>")).isEqualTo("3 < 4, and 5 > 4");
    }

    @Test
    void readMoreAtTheEndMeansPartOfThePost() {
        PostText.Result r = PostText.read("<p>Start.</p> <p> <a href=\"https://x.example/p/y\"> Read more </a> </p> ", "");
        assertThat(r.partial()).isTrue();
        assertThat(r.text()).isEqualTo("Start.");
        assertThat(PostText.read("<p>Read more about it <a href=\"#\">here</a>.</p>", "").partial()).isFalse();
    }
}
