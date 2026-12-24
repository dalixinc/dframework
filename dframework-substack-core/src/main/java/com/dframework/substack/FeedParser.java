package com.dframework.substack;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Reads an RSS 2.0 feed, as Substack publishes one. The parser takes no document type and fetches nothing: no
 * DTDs, no external entities, no XInclude. Each post's text comes from {@code content:encoded}; the short
 * {@code description} is kept only as a subtitle.
 */
public final class FeedParser {

    static final String CONTENT = "http://purl.org/rss/1.0/modules/content/";
    static final String DC = "http://purl.org/dc/elements/1.1/";

    private FeedParser() {
    }

    /**
     * @param bytes what the address answered
     * @param uri   the feed's address, for the posts and the messages
     * @throws FeedProblem if it isn't an RSS feed, saying what it was instead when that's clear
     */
    public static Feed parse(byte[] bytes, URI uri) throws FeedProblem {
        Document doc;
        try {
            doc = builder().parse(new ByteArrayInputStream(bytes));
        } catch (SAXException | IOException e) {
            throw notAFeed(bytes, uri);
        }
        Element rss = doc.getDocumentElement();
        Element channel = rss == null || !"rss".equals(rss.getLocalName()) ? null : child(rss, null, "channel");
        if (channel == null) {
            throw notAFeed(bytes, uri);
        }
        String name = text(channel, null, "title");
        if (name.isBlank()) {
            name = uri.getHost();
        }
        List<Post> posts = new ArrayList<>();
        NodeList items = channel.getElementsByTagNameNS("*", "item");
        for (int i = 0; i < items.getLength(); i++) {
            Element item = (Element) items.item(i);
            String subtitle = PostText.read(text(item, null, "description"), "").text();
            String html = text(item, CONTENT, "encoded");
            PostText.Result body = PostText.read(html, text(item, null, "link"));
            if (body.text().codePoints().noneMatch(Character::isLetterOrDigit)) {
                // nothing but "..." and a "Read more" link, or no content:encoded at all
                body = new PostText.Result(subtitle, true);
            }
            posts.add(new Post(uri, name, text(item, null, "title").strip(), text(item, null, "link").strip(),
                    text(item, DC, "creator").strip(), date(text(item, null, "pubDate")), subtitle, body.text(),
                    body.partial()));
        }
        return new Feed(uri, name.strip(), text(channel, null, "link").strip(), posts);
    }

    private static FeedProblem notAFeed(byte[] bytes, URI uri) {
        String start = new String(bytes, 0, Math.min(bytes.length, 2048), StandardCharsets.UTF_8)
                .toLowerCase(Locale.ROOT);
        return new FeedProblem(start.contains("<html") || start.contains("<!doctype html")
                ? uri + " answered with a web page, not a feed. Check the publication's address."
                : uri + " didn't answer with an RSS feed. Check the publication's address.");
    }

    private static DocumentBuilder builder() throws FeedProblem {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            DocumentBuilder b = f.newDocumentBuilder();
            b.setErrorHandler(new DefaultHandler());   // quiet: a page that isn't XML is refused, not printed
            return b;
        } catch (ParserConfigurationException e) {
            throw new FeedProblem("This Java can't read feeds safely: " + e.getMessage(), e);
        }
    }

    /** The first child element called {@code local}, in {@code ns} (null: no namespace). */
    private static Element child(Element parent, String ns, String local) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && local.equals(e.getLocalName())
                    && (ns == null ? e.getNamespaceURI() == null : ns.equals(e.getNamespaceURI()))) {
                return e;
            }
        }
        return null;
    }

    private static String text(Element parent, String ns, String local) {
        Element e = child(parent, ns, local);
        return e == null ? "" : e.getTextContent();
    }

    static Optional<Instant> date(String s) {
        try {
            return Optional.of(ZonedDateTime.parse(s.strip(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
