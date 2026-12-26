/**
 * Spring and Spring Boot's engine, with no user interface: the tour's four parts, read from {@code tour.txt}, the
 * place in each part, the pictures, and every word both screens show. It draws with Special Relativity's pen, and
 * its How it works file is in the same format.
 */
module com.dframework.spring {
    requires transitive com.dframework.relativity;

    exports com.dframework.spring;
}
