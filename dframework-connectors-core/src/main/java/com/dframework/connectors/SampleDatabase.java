package com.dframework.connectors;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * The SQLite sample database: the {@link Bookshop} as three tables, {@code authors}, {@code books} and
 * {@code sales}. It's made the first time it's needed, in the person's own folder rather than the program's, which
 * may be read-only.
 */
public final class SampleDatabase {

    /** A query to pick from: its name in the list, and its SQL. */
    public record Example(String name, String sql) {
        @Override
        public String toString() {
            return name;
        }
    }

    public static final List<Example> EXAMPLES = List.of(
            new Example("List all books", "SELECT id, title, year, genre, price, stock\nFROM books\nORDER BY title"),
            new Example("Books per author", """
                    SELECT a.name AS author, COUNT(b.id) AS books, MIN(b.year) AS first, MAX(b.year) AS last
                    FROM authors a JOIN books b ON b.author_id = a.id
                    GROUP BY a.name
                    ORDER BY books DESC, author"""),
            new Example("Best sellers", """
                    SELECT b.title, a.name AS author, SUM(s.copies) AS sold
                    FROM sales s
                      JOIN books b ON b.id = s.book_id
                      JOIN authors a ON a.id = b.author_id
                    GROUP BY b.id
                    ORDER BY sold DESC
                    LIMIT 5"""),
            new Example("Out of stock", "SELECT title, price FROM books WHERE stock = 0 ORDER BY title"),
            new Example("Sales by month", """
                    WITH monthly AS (
                      SELECT s.month, SUM(s.copies) AS copies, SUM(s.copies * b.price) AS takings
                      FROM sales s JOIN books b ON b.id = s.book_id
                      GROUP BY s.month
                    )
                    SELECT month, copies, ROUND(takings, 2) AS takings FROM monthly ORDER BY month"""),
            new Example("The tables (SQLite)", "SELECT name, sql FROM sqlite_schema WHERE type = 'table' ORDER BY name"));

    private SampleDatabase() {
    }

    /** Where it's kept: {@code ~/.dframework/connectors-demo/sample.db}, beside the audit log's folder. */
    public static Path defaultFile() {
        return Path.of(System.getProperty("user.home"), ".dframework", "connectors-demo", "sample.db");
    }

    /** Makes the database at {@code file} if it isn't there. @return whether it was made now */
    public static boolean ensure(Path file) throws SQLException, IOException {
        if (Files.isRegularFile(file) && Files.size(file) > 0) {
            return false;
        }
        create(file);
        return true;
    }

    /** Deletes the database at {@code file}, if it's there, and makes it again. */
    public static void reset(Path file) throws SQLException, IOException {
        Files.deleteIfExists(file);
        Files.deleteIfExists(Path.of(file + "-journal"));
        create(file);
    }

    private static void create(Path file) throws SQLException, IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path making = file.resolveSibling(file.getFileName() + ".making");
        Files.deleteIfExists(making);
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + making.toAbsolutePath())) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.executeUpdate("""
                        CREATE TABLE authors (
                          id INTEGER PRIMARY KEY,
                          name TEXT NOT NULL,
                          country TEXT NOT NULL,
                          born INTEGER NOT NULL
                        )""");
                s.executeUpdate("""
                        CREATE TABLE books (
                          id INTEGER PRIMARY KEY,
                          title TEXT NOT NULL,
                          author_id INTEGER NOT NULL REFERENCES authors(id),
                          year INTEGER NOT NULL,
                          genre TEXT NOT NULL,
                          price REAL NOT NULL,
                          stock INTEGER NOT NULL
                        )""");
                s.executeUpdate("""
                        CREATE TABLE sales (
                          book_id INTEGER NOT NULL REFERENCES books(id),
                          month TEXT NOT NULL,
                          copies INTEGER NOT NULL,
                          PRIMARY KEY (book_id, month)
                        )""");
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO authors VALUES (?, ?, ?, ?)")) {
                for (Bookshop.Author a : Bookshop.AUTHORS) {
                    p.setInt(1, a.id());
                    p.setString(2, a.name());
                    p.setString(3, a.country());
                    p.setInt(4, a.born());
                    p.addBatch();
                }
                p.executeBatch();
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO books VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                for (Bookshop.Book b : Bookshop.BOOKS) {
                    p.setInt(1, b.id());
                    p.setString(2, b.title());
                    p.setInt(3, b.authorId());
                    p.setInt(4, b.year());
                    p.setString(5, b.genre());
                    p.setDouble(6, b.price());
                    p.setInt(7, b.stock());
                    p.addBatch();
                }
                p.executeBatch();
            }
            try (PreparedStatement p = c.prepareStatement("INSERT INTO sales VALUES (?, ?, ?)")) {
                for (Bookshop.Sale s : Bookshop.SALES) {
                    p.setInt(1, s.bookId());
                    p.setString(2, s.month());
                    p.setInt(3, s.copies());
                    p.addBatch();
                }
                p.executeBatch();
            }
            c.commit();
        }
        // Made under another name and moved into place, so a half-made database is never used.
        Files.move(making, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE);
    }
}
