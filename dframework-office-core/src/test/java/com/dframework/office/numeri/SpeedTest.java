package com.dframework.office.numeri;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 100,000 filled cells and 10,000 formulas are comfortable. The limits are loose, for a slow computer; the numbers are printed. */
class SpeedTest {

    private interface Job {
        void run() throws IOException;
    }

    private static double ms(Job job) throws IOException {
        long start = System.nanoTime();
        job.run();
        return (System.nanoTime() - start) / 1e6;
    }

    private static String times(List<Double> all) {
        Collections.sort(all);
        return "%.2f (1 in 20 over %.2f)".formatted(all.get(all.size() / 2), all.get(all.size() * 95 / 100));
    }

    /** Ten thousand rows of nine values and a formula, and the formulas are of several kinds. */
    static Book large() throws SheetException {
        Grid.Change grid = Grid.EMPTY.change();
        for (int row = 0; row < 10_000; row++) {
            int r = row + 1;
            for (int column = 0; column < 9; column++) {
                grid.set(row, column, Cell.of(column == 0 ? Value.Number.of(r) : column == 1 ? new Value.Text("Item " + r)
                        : new Value.Number(Numbers.held(new BigDecimal((row * 31 + column * 17) % 9973).movePointLeft(2)))));
            }
            grid.set(row, 9, Cell.of(Formula.of(switch (row % 5) {
                case 0 -> "=C" + r + "*D" + r + "+$C$1";
                case 1 -> "=SUM(C" + r + ":I" + r + ")";
                case 2 -> "=IF(J" + (r - 1) + ">100,ROUND(J" + (r - 1) + "/3,2),J" + (r - 1) + ")";
                case 3 -> "=VLOOKUP(" + (r * 7 % 10_000 + 1) + ",$A$1:$D$10000,3,FALSE)";
                default -> "=SUM(D$" + Math.max(1, r - 200) + ":D" + r + ")";
            })));
        }
        return new Book(List.of(Sheet.empty("Large").with(grid.done())));
    }

    @Test
    void aLargeSheet() throws IOException {
        Book large = large();
        assertEquals(100_000, large.sheet(0).grid().size());
        new Workbook(large);   // warms it up
        Workbook[] made = new Workbook[1];
        double all = ms(() -> made[0] = new Workbook(large));
        Workbook book = made[0];
        List<Double> typing = new ArrayList<>();
        List<Double> linked = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            int at = i;
            typing.add(ms(() -> book.type(0, 500 + at, 20, "new " + at, Entry.UNSAID)));
            linked.add(ms(() -> book.type(0, 500 + at, 3, "4." + at, Entry.UNSAID)));
        }
        double most = ms(() -> book.type(0, 0, 2, "5", Entry.UNSAID));   // $C$1, which two thousand formulas need
        int worked = book.calc().worked();
        double undo = ms(book::undo);
        double insert = ms(() -> book.insertRows(0, 0, 1));
        double sort = ms(() -> book.sort(0, new Area(1, 0, 10_000, 9), List.of(new Workbook.Order(1, true)), false));
        byte[][] file = new byte[1][];
        double save = ms(() -> file[0] = BookFile.write(book));
        double open = ms(() -> assertEquals(book.book(), BookFile.read(file[0]).book()));
        System.out.printf("100,000 cells, 10,000 formulas, in ms: work all out %.0f, type %s, type in a cell formulas need %s, one that %d formulas need %.0f, undo %.0f,"
                + " insert a row %.0f, sort %.0f, save %.0f, open %.0f, file %d KB%n", all, times(typing), times(linked), worked, most, undo, insert, sort, save, open, file[0].length / 1024);
        assertTrue(all < 10_000 && most < 5000 && insert < 10_000 && sort < 10_000 && save < 15_000 && open < 15_000);
        assertTrue(typing.get(200) < 50 && linked.get(200) < 100);
    }
}
