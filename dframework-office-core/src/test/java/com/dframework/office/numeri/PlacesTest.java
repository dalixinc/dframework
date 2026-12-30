package com.dframework.office.numeri;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** Where rows and columns are. */
class PlacesTest {

    @Test
    void theUsualSizes() {
        Places rows = Places.rows(Sheet.empty("a"));
        assertThat(rows.start(0)).isZero();
        assertThat(rows.start(10)).isEqualTo(150);
        assertThat(rows.at(-5)).isZero();
        assertThat(rows.at(149.9)).isEqualTo(9);
        assertThat(rows.at(150)).isEqualTo(10);
        assertThat(rows.at(1e12)).isEqualTo(Area.ROWS - 1);
    }

    @Test
    void someThatAreLargerAndSmaller() throws SheetException {
        Workbook book = new Workbook(Book.blank());
        book.width(0, 1, 2, 100.0);
        book.width(0, 5, 5, 10.0);
        Places columns = Places.columns(book.book().sheet(0));
        double sum = 0;
        for (int column = 0; column < 12; column++) {
            assertThat(columns.start(column)).isEqualTo(sum, within(1e-9));
            assertThat(columns.size(column)).isEqualTo(book.book().sheet(0).width(column), within(1e-9));
            assertThat(columns.at(sum)).isEqualTo(column);
            sum += book.book().sheet(0).width(column);
            assertThat(columns.at(sum - 0.01)).isEqualTo(column);
        }
    }
}
