package com.dframework.kb;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * An App Deck's online help: its own help text, the same in its Swing, JavaFX and web versions, and the User Guide's
 * chapter on it for those who want more. Both come with the App Deck, so they open with no internet.
 *
 * <p>The App Deck's core module has them beside a class of its own: {@code help.md}, which it writes, and
 * {@code guide.md}, which the build cuts from {@code docs/USER_GUIDE.md} (the {@code dframework.deck-help} plugin), so
 * there's only one chapter to write. In {@code help.md}, each topic is a level 3 heading with a few lines under it, and a
 * link to the same subject in the chapter, such as {@code [More in the User Guide](guide#pictures)}.
 */
public final class DeckHelp {

    /** The name of the page with the User Guide's chapter. */
    public static final String GUIDE_TITLE = "User Guide";
    /** How the help's links to the chapter start. What follows is the heading's anchor. */
    public static final String GUIDE_LINK = "guide#";
    /** What the help's button says it does. */
    public static final String HINT = "What each thing does, and how to use it (F1)";
    /** The help's icon on the Outlook bar. */
    public static final String ICON = "help";
    /** The icon of the About box, which sits beside the help on the Outlook bar. */
    public static final String ABOUT_ICON = "about";

    private static final String TOPICS_FILE = "help.md";
    private static final String GUIDE_FILE = "guide.md";

    private final String name;
    private final Function<String, InputStream> files;

    /**
     * @param name  the App Deck's name, such as DPaint
     * @param files opens {@code help.md} and {@code guide.md}, or gives null: {@code getResourceAsStream} of a class beside
     *              them, as another module's resources can't be read from here
     */
    public DeckHelp(String name, Function<String, InputStream> files) {
        this.name = Objects.requireNonNull(name);
        this.files = Objects.requireNonNull(files);
    }

    /** The help's name, on the Help menu and its window, such as DPaint Help. */
    public String title() {
        return name + " Help";
    }

    /** The name of the About box, such as About DPaint. */
    public String about() {
        return "About " + name;
    }

    /** What each thing does, in a few lines each. */
    public Article topics() {
        return read(TOPICS_FILE, title());
    }

    /** The User Guide's chapter. Where it links to another chapter, which isn't here, there are only the words. */
    public Article guide() {
        Article chapter = read(GUIDE_FILE, GUIDE_TITLE);
        UnaryOperator<List<Inline>> words = text -> withoutLinksElsewhere(text, chapter);
        return new Article(chapter.title(), chapter.blocks().stream().map(block -> rewrite(block, words)).toList());
    }

    private Article read(String file, String title) {
        try (InputStream in = files.apply(file)) {
            if (in == null) {
                throw new IllegalStateException(name + "'s " + file + " is missing");
            }
            String words = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            // The reader shows HTML as it's written, and the guide has keys in <kbd> and an address in < >.
            return MarkdownReader.read(words.replaceAll("</?kbd>", "").replaceAll("<(https?://[^>\\s]+)>", "$1"), title);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * What's wrong with the help, for the tests: a page that isn't this App Deck's, a topic with no link to the chapter, or
     * a link to a heading that isn't there. Empty if nothing is.
     */
    public List<String> problems() {
        List<String> problems = new ArrayList<>();
        Article topics = topics();
        Article guide = guide();
        if (!topics.title().equals(title())) {
            problems.add("the help is called " + topics.title() + ", not " + title());
        }
        if (guide.contents().isEmpty() || !guide.contents().getFirst().plainText().matches("\\d+\\. " + java.util.regex.Pattern.quote(name))) {
            problems.add("the User Guide's chapter isn't " + name + "'s");
        }
        String topic = "";
        boolean linked = true;
        for (Block block : topics.blocks()) {
            if (block instanceof Block.Heading heading) {
                if (!linked) {
                    problems.add(topic + " has no link to the User Guide");
                }
                topic = heading.plainText();
                linked = heading.level() != 3;
            }
            for (Inline.Link link : links(block)) {
                boolean toGuide = link.target().startsWith(GUIDE_LINK);
                linked |= toGuide;
                boolean there = toGuide ? guide.heading(link.target().substring(GUIDE_LINK.length())).isPresent()
                        : link.isInternal() && topics.heading(link.anchor()).isPresent();
                if (!there) {
                    problems.add(topic + " links to " + link.target() + ", which isn't there");
                }
            }
        }
        if (!linked) {
            problems.add(topic + " has no link to the User Guide");
        }
        return problems;
    }

    /** The help and the chapter, for a web page to draw: only words and what they are, with no HTML. */
    public Map<String, Object> pages() {
        return Map.of("title", title(), "guideTitle", GUIDE_TITLE,
                "topics", topics().blocks().stream().map(DeckHelp::block).toList(),
                "guide", guide().blocks().stream().map(DeckHelp::block).toList());
    }

    // ---------------------------------------------------------------- links

    private static List<Inline.Link> links(Block block) {
        List<Inline.Link> links = new ArrayList<>();
        rewrite(block, text -> {
            text.stream().flatMap(DeckHelp::linksIn).forEach(links::add);
            return text;
        });
        return links;
    }

    private static Stream<Inline.Link> linksIn(Inline inline) {
        return switch (inline) {
            case Inline.Link link -> Stream.of(link);
            case Inline.Strong strong -> strong.children().stream().flatMap(DeckHelp::linksIn);
            case Inline.Emphasis emphasis -> emphasis.children().stream().flatMap(DeckHelp::linksIn);
            case Inline.Text text -> Stream.empty();
            case Inline.Code code -> Stream.empty();
            case Inline.Break line -> Stream.empty();
        };
    }

    private static List<Inline> withoutLinksElsewhere(List<Inline> text, Article article) {
        return text.stream().flatMap(inline -> switch (inline) {
            case Inline.Link link when !link.isInternal() || article.heading(link.anchor()).isEmpty() -> link.children().stream();
            case Inline.Strong strong -> Stream.of(new Inline.Strong(withoutLinksElsewhere(strong.children(), article)));
            case Inline.Emphasis emphasis -> Stream.of(new Inline.Emphasis(withoutLinksElsewhere(emphasis.children(), article)));
            default -> Stream.of(inline);
        }).toList();
    }

    /** The same block, with each piece of its text put through this. */
    private static Block rewrite(Block block, UnaryOperator<List<Inline>> text) {
        return switch (block) {
            case Block.Heading heading -> new Block.Heading(heading.level(), text.apply(heading.text()), heading.anchor());
            case Block.Paragraph paragraph -> new Block.Paragraph(text.apply(paragraph.text()));
            case Block.ListBlock list -> rewrite(list, text);
            case Block.Table table -> new Block.Table(table.header().stream().map(text).toList(),
                    table.rows().stream().map(row -> row.stream().map(text).toList()).toList());
            case Block.CodeBlock code -> code;
            case Block.Rule rule -> rule;
        };
    }

    private static Block.ListBlock rewrite(Block.ListBlock list, UnaryOperator<List<Inline>> text) {
        return new Block.ListBlock(list.ordered(), list.start(), list.items().stream().map(item -> new Block.ListItem(
                text.apply(item.text()), item.children().stream().map(child -> rewrite(child, text)).toList())).toList());
    }

    // ---------------------------------------------------------------- for the web

    private static Map<String, Object> block(Block block) {
        return switch (block) {
            case Block.Heading h -> Map.of("kind", "heading", "level", h.level(), "anchor", h.anchor(), "text", words(h.text()));
            case Block.Paragraph p -> Map.of("kind", "paragraph", "text", words(p.text()));
            case Block.ListBlock l -> Map.of("kind", "list", "ordered", l.ordered(), "items", l.items().stream()
                    .map(item -> Map.of("text", words(item.text()),
                            "lists", item.children().stream().map(DeckHelp::block).toList())).toList());
            case Block.CodeBlock c -> Map.of("kind", "code", "text", c.code());
            case Block.Table t -> Map.of("kind", "table", "header", row(t.header()),
                    "rows", t.rows().stream().map(DeckHelp::row).toList());
            case Block.Rule r -> Map.of("kind", "rule");
        };
    }

    private static List<List<Map<String, Object>>> row(List<List<Inline>> cells) {
        return cells.stream().map(DeckHelp::words).toList();
    }

    private static List<Map<String, Object>> words(List<Inline> inlines) {
        return inlines.stream().map(DeckHelp::word).toList();
    }

    private static Map<String, Object> word(Inline inline) {
        return switch (inline) {
            case Inline.Text t -> Map.of("kind", "text", "text", t.text());
            case Inline.Code c -> Map.of("kind", "code", "text", c.code());
            case Inline.Strong s -> Map.of("kind", "strong", "children", words(s.children()));
            case Inline.Emphasis e -> Map.of("kind", "emphasis", "children", words(e.children()));
            case Inline.Link l -> Map.of("kind", "link", "to", l.target(), "children", words(l.children()));
            case Inline.Break b -> Map.of("kind", "break");
        };
    }
}
