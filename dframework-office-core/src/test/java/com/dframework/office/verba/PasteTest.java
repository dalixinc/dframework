package com.dframework.office.verba;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** What's pasted, all of which could be from anywhere. */
class PasteTest {

    private static Doc html(String html) {
        return HtmlReader.read(html).doc();
    }

    @Test
    void keepsTheWordsAndTheirFormatting() {
        Doc doc = html("<h2>News</h2><p>One <b>bold</b>, <i>italic</i> &amp; <a href=\"https://example.com/\">a link</a>.<br>Next&nbsp;line</p>"
                + "<p style='text-align: center; color:#ff0000'>Red</p><ol><li>first<ul><li>inside</li></ul></li><li>second</li></ol><p>caf&eacute; &#233; &#x3B1;</p>");
        assertThat(doc.text()).isEqualTo("News\nOne bold, italic & a link.\u000BNext\u00A0line\nRed\nfirst\ninside\nsecond\ncaf&eacute; \u00e9 \u03b1");
        assertThat(doc.marks()).containsExactly("", "", "", "1.", "\u25e6", "2.", "");
        assertThat(doc.paragraphs().getFirst().style()).isEqualTo(Style.HEADING_2);
        assertThat(doc.formatAt(doc.text().indexOf("bold") + 2).bold()).isTrue();
        assertThat(doc.formatAt(doc.text().indexOf("link") + 2).link()).isEqualTo("https://example.com/");
        assertThat(doc.paragraphs().get(2).format().align()).isEqualTo(ParaFormat.Align.CENTRE);
        assertThat(doc.formatAt(doc.text().indexOf("Red") + 1).colour()).isEqualTo(0xFF0000);
    }

    @Test
    void nothingElseGetsIn() {
        HtmlReader.Read read = HtmlReader.read("<p onclick='x()'>a<script>alert('<p>no</p>')</script><style>p{}</style>b"
                + "<a href='javascript:x()'>c</a><a href=\"data:text/html,x\">d</a><a href='file:///etc/passwd'>e</a>"
                + "<iframe src='https://example.com'>no</iframe><object data=x>no</object><img src='https://example.com/spy.png'><img src='file:///etc/passwd'></p>");
        assertThat(read.doc().text()).isEqualTo("abcde");
        assertThat(read.doc().paragraphs().getFirst().runs()).allMatch(run -> run.format().link() == null);
        assertThat(read.left()).isEqualTo(2);
    }

    @Test
    void takesPicturesThatAreInIt() {
        String data = Base64.getEncoder().encodeToString(Samples.file("png", 120, 80));
        HtmlReader.Read read = HtmlReader.read("<p>x<img width=40 src=\"data:image/png;base64," + data + "\">y</p><img src=\"data:image/png;base64,AAAA\">");
        assertThat(read.doc().text()).isEqualTo("x\uFFFCy");
        assertThat(((Run.Picture) read.doc().after(1)).width()).isEqualTo(30);
        assertThat(read.left()).isEqualTo(1);
    }

    @Test
    @Timeout(20)
    void badPagesAreOnlyBadPages() {
        for (String bad : List.of("<", "<p", "</", "</p></p></b>", "<!--", "<b><i></b></i>x", "<a href=\"", "&#xFFFFFF;&#55555;&;&#;", "<script>", "a < b > c",
                "<p style=\"font-size:9.9.9pt;color:rgb(999,999,999)\">x</p>", "<li>x", "<td>x<td>y", "<div>".repeat(100_000) + "deep", "<".repeat(200_000),
                "<!--EndFragment--><!--StartFragment-->", "<p a='".repeat(20_000), "&".repeat(200_000), "<script>".repeat(50_000))) {
            assertThat(html(bad)).isNotNull();
        }
        assertThat(html("a < b").text()).isEqualTo("a < b");
    }

    @Test
    void whatIsCopiedCanBePastedInEachForm() throws DocException {
        Doc all = Samples.everything();
        Doc rich = new Clipped(null, Clipped.rtf(all), null, null, null, null).best().doc();
        assertThat(rich.text()).isEqualTo(all.text());
        assertThat(rich.marks()).isEqualTo(all.marks());
        Doc web = html(Clipped.html(all));
        assertThat(web.text().replace("\u00A0", "").replaceAll("[\\s]+", "")).isEqualTo(all.text().replace("\u00A0", "").replaceAll("[\\s]+", ""));
    }

    @Test
    void takesTheBestThereIs() {
        Clipped both = new Clipped(null, "{\\rtf1 {\\b rich}}".getBytes(java.nio.charset.StandardCharsets.US_ASCII), "<p>web</p>", null, null, "plain");
        assertThat(both.best().doc().text()).isEqualTo("rich");
        assertThat(new Clipped(null, "not rtf".getBytes(java.nio.charset.StandardCharsets.US_ASCII), "<p>web</p>", null, null, "plain").best().doc().text()).isEqualTo("web");
        assertThat(new Clipped(null, null, null, null, null, "plain").best()).isNull();
    }
}
