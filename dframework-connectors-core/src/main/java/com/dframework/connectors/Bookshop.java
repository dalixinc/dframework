package com.dframework.connectors;

import java.util.List;
import java.util.Optional;

/**
 * The sample bookshop that both of Connectors Demo's tabs show: the SQLite sample database holds it as tables, and
 * the sample API serves it as JSON, so the two tabs tell one story. Classic books, long out of copyright.
 */
public final class Bookshop {

    /** An author. {@code born} is the year. */
    public record Author(int id, String name, String country, int born) {
    }

    /** A book. {@code price} is in pounds; {@code stock} is copies on the shelf. */
    public record Book(int id, String title, int authorId, int year, String genre, double price, int stock) {
    }

    /** Copies of a book sold in a month, such as {@code 2026-11}. */
    public record Sale(int bookId, String month, int copies) {
    }

    public static final List<Author> AUTHORS = List.of(
            new Author(1, "Jane Austen", "England", 1775),
            new Author(2, "Charles Dickens", "England", 1812),
            new Author(3, "Mary Shelley", "England", 1797),
            new Author(4, "Herman Melville", "United States", 1819),
            new Author(5, "Leo Tolstoy", "Russia", 1828),
            new Author(6, "Fyodor Dostoevsky", "Russia", 1821),
            new Author(7, "Jules Verne", "France", 1828),
            new Author(8, "Arthur Conan Doyle", "Scotland", 1859),
            new Author(9, "H. G. Wells", "England", 1866),
            new Author(10, "Louisa May Alcott", "United States", 1832));

    public static final List<Book> BOOKS = List.of(
            new Book(1, "Pride and Prejudice", 1, 1813, "Romance", 7.99, 12),
            new Book(2, "Emma", 1, 1815, "Romance", 6.99, 5),
            new Book(3, "Persuasion", 1, 1817, "Romance", 6.49, 3),
            new Book(4, "Great Expectations", 2, 1861, "Classic", 8.99, 9),
            new Book(5, "A Christmas Carol", 2, 1843, "Classic", 4.99, 30),
            new Book(6, "Bleak House", 2, 1853, "Classic", 10.99, 2),
            new Book(7, "Frankenstein", 3, 1818, "Horror", 5.99, 14),
            new Book(8, "Moby-Dick", 4, 1851, "Adventure", 9.49, 4),
            new Book(9, "War and Peace", 5, 1869, "Classic", 14.99, 6),
            new Book(10, "Anna Karenina", 5, 1878, "Romance", 11.99, 7),
            new Book(11, "Crime and Punishment", 6, 1866, "Classic", 9.99, 8),
            new Book(12, "The Brothers Karamazov", 6, 1880, "Classic", 12.99, 0),
            new Book(13, "Twenty Thousand Leagues Under the Seas", 7, 1870, "Science fiction", 7.49, 10),
            new Book(14, "Around the World in Eighty Days", 7, 1872, "Adventure", 6.99, 11),
            new Book(15, "Journey to the Centre of the Earth", 7, 1864, "Science fiction", 6.49, 4),
            new Book(16, "A Study in Scarlet", 8, 1887, "Mystery", 5.49, 6),
            new Book(17, "The Hound of the Baskervilles", 8, 1902, "Mystery", 6.99, 15),
            new Book(18, "The Time Machine", 9, 1895, "Science fiction", 5.99, 13),
            new Book(19, "The War of the Worlds", 9, 1898, "Science fiction", 6.49, 9),
            new Book(20, "The Invisible Man", 9, 1897, "Science fiction", 5.99, 0),
            new Book(21, "Little Women", 10, 1868, "Classic", 7.99, 8));

    public static final List<Sale> SALES = List.of(
            new Sale(1, "2026-10", 14), new Sale(1, "2026-11", 18), new Sale(1, "2026-12", 25),
            new Sale(4, "2026-10", 6), new Sale(4, "2026-11", 7),
            new Sale(5, "2026-11", 22), new Sale(5, "2026-12", 61),
            new Sale(7, "2026-10", 19), new Sale(7, "2026-11", 8),
            new Sale(8, "2026-12", 3),
            new Sale(9, "2026-11", 4), new Sale(9, "2026-12", 9),
            new Sale(11, "2026-10", 5),
            new Sale(13, "2026-11", 7), new Sale(14, "2026-12", 12),
            new Sale(17, "2026-10", 11), new Sale(17, "2026-12", 16),
            new Sale(18, "2026-11", 10), new Sale(19, "2026-12", 8),
            new Sale(21, "2026-12", 20));

    private Bookshop() {
    }

    public static Optional<Book> book(int id) {
        return BOOKS.stream().filter(b -> b.id() == id).findFirst();
    }

    public static Optional<Author> author(int id) {
        return AUTHORS.stream().filter(a -> a.id() == id).findFirst();
    }
}
