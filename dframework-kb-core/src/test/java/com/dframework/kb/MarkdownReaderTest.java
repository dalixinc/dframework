package com.dframework.kb;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The Markdown reader, on the kinds of Markdown the knowledge base's articles use. */
class MarkdownReaderTest {

    private static List<Block> blocks(String markdown) {
        return MarkdownReader.read(markdown, "Fallback").blocks();
    }

    @Test
    void headingsGetGitHubsAnchors() {
        List<Block> blocks = blocks("""
                # Title
                ## 3. Summary of Releases (Java 1.0 to Java 27, plus Planned Java 28)
                ### Java SE 8 (18 March 2014) — Long-Term Support
                ### 8.5 The Java Platform Module System (Java 9)
                ### Records and Pattern Matching for `switch`
                ## Notes
                ## Notes
                """);
        assertThat(blocks).extracting(b -> ((Block.Heading) b).anchor()).containsExactly(
                "title",
                "3-summary-of-releases-java-10-to-java-27-plus-planned-java-28",
                "java-se-8-18-march-2014--long-term-support",
                "85-the-java-platform-module-system-java-9",
                "records-and-pattern-matching-for-switch",
                "notes",
                "notes-1");
        assertThat(((Block.Heading) blocks.get(2)).level()).isEqualTo(3);
    }

    @Test
    void theTitleIsTheFirstTopHeadingOrTheFallback() {
        assertThat(MarkdownReader.read("Intro\n\n# The Title\n", "Fallback").title()).isEqualTo("The Title");
        assertThat(MarkdownReader.read("## Only a section\n", "Fallback").title()).isEqualTo("Fallback");
    }

    @Test
    void paragraphLinesJoinAndTwoSpacesBreakALine() {
        List<Block> blocks = blocks("*Written by Una.*  \n*Date: 24 December 2026.*\nSame line.\n\nNext paragraph.");
        assertThat(blocks).hasSize(2);
        List<Inline> first = ((Block.Paragraph) blocks.get(0)).text();
        assertThat(first).containsExactly(
                new Inline.Emphasis(List.of(new Inline.Text("Written by Una."))),
                new Inline.Break(),
                new Inline.Emphasis(List.of(new Inline.Text("Date: 24 December 2026."))),
                new Inline.Text(" Same line."));
    }

    @Test
    void boldItalicCodeAndLinksAreRead() {
        List<Inline> text = MarkdownReader.inlines(
                "**JEP 401 — Value Objects *(planned)*:** see [Section 7](#7-modules) and `List<String>`.");
        assertThat(text).containsExactly(
                new Inline.Strong(List.of(new Inline.Text("JEP 401 — Value Objects "),
                        new Inline.Emphasis(List.of(new Inline.Text("(planned)"))), new Inline.Text(":"))),
                new Inline.Text(" see "),
                new Inline.Link(List.of(new Inline.Text("Section 7")), "#7-modules"),
                new Inline.Text(" and "),
                new Inline.Code("List<String>"),
                new Inline.Text("."));
        Inline.Link link = (Inline.Link) text.get(2);
        assertThat(link.isInternal()).isTrue();
        assertThat(link.anchor()).isEqualTo("7-modules");
    }

    @Test
    void starsThatAreNotEmphasisStayAsText() {
        assertThat(MarkdownReader.inlines("2 * 3 * 4, and a lone * star"))
                .containsExactly(new Inline.Text("2 * 3 * 4, and a lone * star"));
        assertThat(MarkdownReader.inlines("an \\*escaped\\* star"))
                .containsExactly(new Inline.Text("an *escaped* star"));
        assertThat(MarkdownReader.inlines("`a * b` then *c*")).containsExactly(
                new Inline.Code("a * b"), new Inline.Text(" then "),
                new Inline.Emphasis(List.of(new Inline.Text("c"))));
    }

    @Test
    void htmlIsTextExceptALineBreak() {
        assertThat(MarkdownReader.inlines("<b>not bold</b><br/>next")).containsExactly(
                new Inline.Text("<b>not bold</b>"), new Inline.Break(), new Inline.Text("next"));
    }

    @Test
    void listsNestByIndentAndNumberedListsKeepTheirStart() {
        List<Block> blocks = blocks("""
                **When static imports help:**
                - Mathematical formulas.
                - Standard libraries:
                  - Regular expressions.
                  - Logging.
                - Oracle gave two clear reasons:
                  1. Modules made it practical.
                  2. Independent release velocity.

                3. Three
                4. Four
                """);
        assertThat(blocks).hasSize(3);
        assertThat(blocks.get(0)).isInstanceOf(Block.Paragraph.class);
        Block.ListBlock bullets = (Block.ListBlock) blocks.get(1);
        assertThat(bullets.ordered()).isFalse();
        assertThat(bullets.items()).hasSize(3);
        assertThat(bullets.items().get(1).children()).singleElement()
                .satisfies(l -> assertThat(l.items()).hasSize(2));
        Block.ListBlock reasons = bullets.items().get(2).children().getFirst();
        assertThat(reasons.ordered()).isTrue();
        assertThat(reasons.items()).extracting(i -> Inline.plain(i.text()))
                .containsExactly("Modules made it practical.", "Independent release velocity.");
        Block.ListBlock numbered = (Block.ListBlock) blocks.get(2);
        assertThat(numbered.ordered()).isTrue();
        assertThat(numbered.start()).isEqualTo(3);
    }

    @Test
    void fencedCodeKeepsItsTextAndLanguage() {
        List<Block> blocks = blocks("""
                ```java
                // a comment, not a heading
                # not a heading
                List<Integer> xs = new ArrayList<>();
                ```

                ```mermaid
                graph LR
                ```
                """);
        assertThat(blocks).containsExactly(
                new Block.CodeBlock("java", "// a comment, not a heading\n# not a heading\nList<Integer> xs = new ArrayList<>();"),
                new Block.CodeBlock("mermaid", "graph LR"));
        assertThat(((Block.CodeBlock) blocks.get(1)).isDiagram()).isTrue();
    }

    @Test
    void tablesSplitOnPipesButNotInsideCode() {
        List<Block> blocks = blocks("""
                | Version | Headline Additions |
                |---|---|
                | Java SE 7 | multi-catch (`IOException | SecurityException`) |
                | Java SE 8 | **Yes** |
                | Short |
                """);
        Block.Table table = (Block.Table) blocks.getFirst();
        assertThat(table.header()).extracting(Inline::plain).containsExactly("Version", "Headline Additions");
        assertThat(table.rows()).hasSize(3);
        assertThat(Inline.plain(table.rows().get(0).get(1))).isEqualTo("multi-catch (IOException | SecurityException)");
        assertThat(table.rows().get(1).get(1)).containsExactly(new Inline.Strong(List.of(new Inline.Text("Yes"))));
        assertThat(table.rows().get(2)).hasSize(2);
        assertThat(table.rows().get(2).get(1)).isEmpty();
    }

    @Test
    void aDividingLineIsARule() {
        assertThat(blocks("Above\n\n---\n\nBelow")).containsExactly(
                new Block.Paragraph(List.of(new Inline.Text("Above"))), new Block.Rule(),
                new Block.Paragraph(List.of(new Inline.Text("Below"))));
    }

    @Test
    void windowsLineEndingsReadTheSame() {
        assertThat(blocks("# Title\r\n\r\nText\r\n")).isEqualTo(blocks("# Title\n\nText\n"));
    }

    // ---- the Java article itself ----------------------------------------------------------

    @Test
    void theJavaArticleReads() {
        Article java = KnowledgeArticle.JAVA.read().orElseThrow();
        assertThat(java.title()).isEqualTo("Java History from Java 1.0 to Java 27 (Version 1)");
        assertThat(java.contents()).extracting(Block.Heading::plainText)
                .contains("1. How Java Releases Work", "Java SE 21 (19 September 2023) — Long-Term Support (DFramework Baseline)",
                        "8.7 Virtual Threads (Java 21) and Scoped Values (Java 25)", "10. Sources");
        assertThat(java.blocks()).filteredOn(Block.CodeBlock.class::isInstance).hasSizeGreaterThan(40);
        assertThat(java.blocks()).filteredOn(Block.Table.class::isInstance).hasSize(4);
        assertThat(java.blocks()).filteredOn(b -> b instanceof Block.CodeBlock c && c.isDiagram()).hasSize(2);
    }

    @Test
    void everyLinkInTheJavaArticleFindsItsHeading() {
        assertEveryLinkFindsItsHeading(KnowledgeArticle.JAVA.read().orElseThrow(), 12);
    }

    @Test
    void everyLinkInTheSecurityArticleFindsItsHeading() {
        assertEveryLinkFindsItsHeading(KnowledgeArticle.SECURITY.read().orElseThrow(), 11);
    }

    private static void assertEveryLinkFindsItsHeading(Article article, int atLeast) {
        List<Inline.Link> links = new ArrayList<>();
        for (Block block : article.blocks()) {
            switch (block) {
                case Block.Paragraph p -> collect(p.text(), links);
                case Block.ListBlock l -> collect(l, links);
                case Block.Table t -> {
                    t.header().forEach(c -> collect(c, links));
                    t.rows().forEach(r -> r.forEach(c -> collect(c, links)));
                }
                default -> { }
            }
        }
        assertThat(links).hasSizeGreaterThanOrEqualTo(atLeast);
        assertThat(links).allSatisfy(link -> {
            assertThat(link.isInternal()).as(link.target()).isTrue();
            assertThat(article.heading(link.anchor())).as(link.target()).isPresent();
        });
    }

    private static void collect(Block.ListBlock list, List<Inline.Link> links) {
        for (Block.ListItem item : list.items()) {
            collect(item.text(), links);
            item.children().forEach(child -> collect(child, links));
        }
    }

    private static void collect(List<Inline> inlines, List<Inline.Link> links) {
        for (Inline inline : inlines) {
            switch (inline) {
                case Inline.Link l -> links.add(l);
                case Inline.Strong s -> collect(s.children(), links);
                case Inline.Emphasis e -> collect(e.children(), links);
                default -> { }
            }
        }
    }

    @Test
    void everyLinkInTheControlMArticleFindsItsHeading() {
        assertEveryLinkFindsItsHeading(KnowledgeArticle.CONTROL_M.read().orElseThrow(), 15);
    }

    @Test
    void theControlMArticleReadsWhole() {
        Article controlM = KnowledgeArticle.CONTROL_M.read().orElseThrow();
        assertThat(controlM.title()).isEqualTo("Control-M: BMC's Workload Orchestration System (Version 2)");
        assertThat(controlM.contents()).extracting(Block.Heading::plainText)
                .contains("1. What Control-M Is", "10. Getting Results Back After Triggering Work",
                        "11.3 A Worked Failure: The Log and the Output Side by Side",
                        "12. Managed File Transfer, Including SFTP", "15. Sources");
        assertThat(controlM.blocks()).filteredOn(Block.Table.class::isInstance).hasSize(12);
        assertThat(controlM.blocks()).filteredOn(b -> b instanceof Block.CodeBlock c && c.isDiagram()).hasSize(11);
        assertThat(controlM.blocks()).filteredOn(b -> b instanceof Block.CodeBlock c && "json".equals(c.language()))
                .hasSize(7);
        // A command's placeholder in angle brackets stays as written, in code and in a table.
        assertThat(controlM.blocks()).anySatisfy(b -> assertThat(b).isInstanceOfSatisfying(Block.CodeBlock.class,
                c -> assertThat(c.code()).contains("ctm run job:log::get \"<jobId of the failed job>\"")));
        assertThat(controlM.blocks()).anySatisfy(b -> assertThat(b).isInstanceOfSatisfying(Block.Table.class,
                t -> assertThat(t.rows()).anySatisfy(r -> assertThat(Inline.plain(r.get(0)))
                        .isEqualTo("ctm run <jobDefinitionsFile>"))));
    }

    @Test
    void theSecurityArticleReadsWhole() {
        Article security = KnowledgeArticle.SECURITY.read().orElseThrow();
        assertThat(KnowledgeArticle.SECURITY.isAvailable()).isTrue();
        assertThat(security.title()).isEqualTo("A History of Computer Security: From SSL to Post-Quantum TLS (Version 1)");
        assertThat(security.contents()).extracting(Block.Heading::plainText)
                .contains("1. Introduction: What Computer Security Tries to Achieve", "6.1 Diffie-Hellman Key Exchange "
                        + "(With a Real Worked Example)", "11. Sources and Primary Standards");
        assertThat(security.blocks()).filteredOn(Block.Table.class::isInstance).hasSize(6);
        assertThat(security.blocks()).filteredOn(b -> b instanceof Block.CodeBlock c && c.isDiagram()).hasSize(9);
        assertThat(security.blocks()).filteredOn(b -> b instanceof Block.CodeBlock c && "java".equals(c.language()))
                .hasSize(1);
    }

    @Test
    void anEntryWithNoArticleYetReadsEmpty() {
        KnowledgeArticle unwritten = new KnowledgeArticle("test.unwritten", "Unwritten", "Not written yet.", "notes",
                null, "This article isn't in the knowledge base yet.");
        assertThat(unwritten.isAvailable()).isFalse();
        assertThat(unwritten.read()).isEmpty();
        assertThat(KnowledgeArticle.all()).extracting(KnowledgeArticle::name)
                .containsExactly("Control-M Knowledge", "Java Knowledge", "Security Knowledge");
        assertThat(KnowledgeArticle.all()).allSatisfy(a -> {
            assertThat(a.isAvailable()).isTrue();
            assertThat(a.iconUrl()).isNotNull();
        });
    }
}
