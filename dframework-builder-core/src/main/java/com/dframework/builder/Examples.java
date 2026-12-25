package com.dframework.builder;

import java.util.List;
import java.util.Map;

/** Designs to start from, built on Connectors Demo's samples so they work with nothing set up. */
public final class Examples {

    private Examples() {
    }

    /** Every example, in the order the builder offers them. */
    public static List<CartridgeDesign> all() {
        return List.of(bookFinder(), bookApi());
    }

    /** Find a book in the sample bookshop by part of its title, and, with the switch on, only those in stock. */
    public static CartridgeDesign bookFinder() {
        return new CartridgeDesign("book-finder", "Book Finder",
                "Find a book in the sample bookshop by part of its title.", CartridgeDesign.DEFAULT_GROUP,
                List.of(
                        new Widget("heading1", WidgetKind.HEADING, Map.of("text", "Book Finder")),
                        new Widget("text1", WidgetKind.TEXT, Map.of("text", "Type part of a title, or nothing for "
                                + "every book, and press Find. It reads Connectors Demo's sample bookshop.")),
                        new Widget("title", WidgetKind.FIELD, Map.of("label", "Title", "placeholder",
                                "part of a title, such as the")),
                        new Widget("inStock", WidgetKind.SWITCH, Map.of("label", "Only books in stock")),
                        new Widget("find", WidgetKind.BUTTON, Map.of("label", "Find", "action", "run",
                                "connector", "books", "show", "results")),
                        new Widget("clear", WidgetKind.BUTTON, Map.of("label", "Clear", "action", "clear")),
                        new Widget("results", WidgetKind.TABLE),
                        new Widget("hood", WidgetKind.UNDER_THE_HOOD)),
                List.of(new Connector("books", ConnectorKind.SQL, Map.of("database", "sample", "sql", """
                        SELECT b.title, a.name AS author, b.year, b.genre, b.price, b.stock
                        FROM books b JOIN authors a ON a.id = b.author_id
                        WHERE b.title LIKE '%' || {title} || '%'
                          AND ({inStock} = 'false' OR b.stock > 0)
                        ORDER BY b.title"""))));
    }

    /** Look up a book on Connectors Demo's sample API by its number, as JSON. */
    public static CartridgeDesign bookApi() {
        return new CartridgeDesign("book-api", "Book API",
                "Ask Connectors Demo's sample API for a book by its number.", CartridgeDesign.DEFAULT_GROUP,
                List.of(
                        new Widget("heading1", WidgetKind.HEADING, Map.of("text", "Book API")),
                        new Widget("text1", WidgetKind.TEXT, Map.of("text", "Start the sample API first: Connectors "
                                + "Demo, REST API, Start sample API. Then type a book's number, from 1 to 21, and "
                                + "press Ask.")),
                        new Widget("book", WidgetKind.FIELD, Map.of("label", "Book number", "check", "number",
                                "value", "1")),
                        new Widget("ask", WidgetKind.BUTTON, Map.of("label", "Ask", "action", "run",
                                "connector", "lookup", "show", "answer")),
                        new Widget("all", WidgetKind.BUTTON, Map.of("label", "All books", "action", "run",
                                "connector", "everything", "show", "books")),
                        new Widget("answer", WidgetKind.OUTPUT, Map.of("label", "The answer")),
                        new Widget("books", WidgetKind.TABLE, Map.of("label", "Every book")),
                        new Widget("hood", WidgetKind.UNDER_THE_HOOD)),
                List.of(new Connector("lookup", ConnectorKind.REST, Map.of("method", "GET",
                                "address", "http://127.0.0.1:8765/api/books/{book}", "headers",
                                "Accept: application/json")),
                        new Connector("everything", ConnectorKind.REST, Map.of("method", "GET",
                                "address", "http://127.0.0.1:8765/api/books", "headers",
                                "Accept: application/json"))));
    }
}
