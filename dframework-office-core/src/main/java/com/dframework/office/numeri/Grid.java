package com.dframework.office.numeri;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * A sheet's cells. It never changes. One that's made from another shares all the rows that are the same, so undo can keep
 * a thousand of them, and what has changed is quickly found. Only cells with something in them take any room.
 */
public final class Grid {

    static final Grid EMPTY = new Grid(new Row[0][], 0);
    private static final int BLOCK = 256;

    /** The cells of one row that there are, from left to right. */
    record Row(int[] columns, Cell[] cells) {

        Cell at(int column) {
            int place = Arrays.binarySearch(columns, column);
            return place < 0 ? null : cells[place];
        }

        int from(int column) {
            int place = Arrays.binarySearch(columns, column);
            return place < 0 ? -place - 1 : place;
        }
    }

    /** Looks at a cell that's there. */
    public interface Each {
        void cell(int row, int column, Cell cell);
    }

    /** Hears about a cell that isn't the same in two grids. Either can be null. */
    interface Changed {
        void cell(int row, int column, Cell before, Cell after);
    }

    private final Row[][] blocks;
    private final int size;

    private Grid(Row[][] blocks, int size) {
        this.blocks = blocks;
        this.size = size;
    }

    /** How many cells there are. */
    public int size() {
        return size;
    }

    Row row(int row) {
        int block = row / BLOCK;
        return block >= blocks.length || blocks[block] == null ? null : blocks[block][row % BLOCK];
    }

    /** The cell, or null if there's nothing in it and it looks as its row or column does. */
    public Cell at(int row, int column) {
        Row there = row(row);
        return there == null ? null : there.at(column);
    }

    /** Every cell there is in an area, a row at a time. */
    public void each(Area area, Each each) {
        int last = Math.min(area.bottom() / BLOCK, blocks.length - 1);
        for (int block = area.top() / BLOCK; block <= last; block++) {
            if (blocks[block] == null) {
                continue;
            }
            int from = Math.max(area.top(), block * BLOCK);
            int to = Math.min(area.bottom(), block * BLOCK + BLOCK - 1);
            for (int row = from; row <= to; row++) {
                Row there = blocks[block][row % BLOCK];
                if (there == null) {
                    continue;
                }
                for (int i = there.from(area.left()); i < there.columns.length && there.columns[i] <= area.right(); i++) {
                    each.cell(row, there.columns[i], there.cells[i]);
                }
            }
        }
    }

    public void each(Each each) {
        each(new Area(0, 0, Area.ROWS - 1, Area.COLUMNS - 1), each);
    }

    /** The smallest area that has every cell with something in it, or null if none has. */
    public Area used() {
        int[] ends = {Integer.MAX_VALUE, Integer.MAX_VALUE, -1, -1};
        each((row, column, cell) -> {
            if (!cell.blank()) {
                ends[0] = Math.min(ends[0], row);
                ends[1] = Math.min(ends[1], column);
                ends[2] = Math.max(ends[2], row);
                ends[3] = Math.max(ends[3], column);
            }
        });
        return ends[2] < 0 ? null : new Area(ends[0], ends[1], ends[2], ends[3]);
    }

    /** Finds what's different, without looking at the rows that both share. */
    static void changes(Grid before, Grid after, Changed changed) {
        for (int block = 0; block < Math.max(before.blocks.length, after.blocks.length); block++) {
            Row[] was = block < before.blocks.length ? before.blocks[block] : null;
            Row[] is = block < after.blocks.length ? after.blocks[block] : null;
            for (int i = 0; was != is && i < BLOCK; i++) {
                Row old = was == null ? null : was[i];
                Row now = is == null ? null : is[i];
                if (old != now) {
                    changes(block * BLOCK + i, old, now, changed);
                }
            }
        }
    }

    private static void changes(int row, Row was, Row is, Changed changed) {
        int a = 0;
        int b = 0;
        int olds = was == null ? 0 : was.columns.length;
        int news = is == null ? 0 : is.columns.length;
        while (a < olds || b < news) {
            int old = a < olds ? was.columns[a] : Integer.MAX_VALUE;
            int now = b < news ? is.columns[b] : Integer.MAX_VALUE;
            int column = Math.min(old, now);
            Cell before = old == column ? was.cells[a++] : null;
            Cell after = now == column ? is.cells[b++] : null;
            if (before != after) {
                changed.cell(row, column, before, after);
            }
        }
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Grid grid) || grid.size != size) {
            return this == other;
        }
        boolean[] same = {true};
        changes(this, grid, (row, column, before, after) -> same[0] &= before != null && before.equals(after));
        return same[0];
    }

    @Override
    public int hashCode() {
        return size;
    }

    Change change() {
        return new Change(this);
    }

    /** The same rows in other places. Each row goes where it's told, or nowhere if that's below 0. */
    Grid moveRows(IntUnaryOperator to) {
        Change moved = EMPTY.change();
        for (int block = 0; block < blocks.length; block++) {
            for (int i = 0; blocks[block] != null && i < BLOCK; i++) {
                int place = blocks[block][i] == null ? -1 : to.applyAsInt(block * BLOCK + i);
                if (place >= 0) {
                    moved.put(place, blocks[block][i]);
                }
            }
        }
        return moved.done();
    }

    /** The same columns in other places, in the same order. */
    Grid moveColumns(IntUnaryOperator to) {
        Change moved = change();
        for (int block = 0; block < blocks.length; block++) {
            for (int i = 0; blocks[block] != null && i < BLOCK; i++) {
                Row old = blocks[block][i];
                if (old == null || to.applyAsInt(old.columns[old.columns.length - 1]) == old.columns[old.columns.length - 1]) {
                    continue;   // nothing in it is as far along as what's moved
                }
                int[] columns = new int[old.columns.length];
                Cell[] cells = new Cell[columns.length];
                int kept = 0;
                for (int c = 0; c < columns.length; c++) {
                    int place = to.applyAsInt(old.columns[c]);
                    if (place >= 0) {
                        columns[kept] = place;
                        cells[kept++] = old.cells[c];
                    }
                }
                moved.put(block * BLOCK + i, kept == 0 ? null : new Row(Arrays.copyOf(columns, kept), Arrays.copyOf(cells, kept)));
            }
        }
        return moved.done();
    }

    /** Makes a grid from another. Use it once. */
    static final class Change {

        /** A row that's being changed. */
        private static final class Open {
            private int[] columns;
            private Cell[] cells;
            private int count;

            Open(Row from) {
                count = from == null ? 0 : from.columns.length;
                columns = from == null ? new int[8] : from.columns.clone();
                cells = from == null ? new Cell[8] : from.cells.clone();
            }

            int set(int column, Cell cell) {
                int place = count > 0 && columns[count - 1] < column ? -count - 1 : Arrays.binarySearch(columns, 0, count, column);
                if (place >= 0) {
                    if (cell != null) {
                        cells[place] = cell;
                        return 0;
                    }
                    System.arraycopy(columns, place + 1, columns, place, count - place - 1);
                    System.arraycopy(cells, place + 1, cells, place, count - place - 1);
                    cells[--count] = null;
                    return -1;
                }
                if (cell == null) {
                    return 0;
                }
                place = -place - 1;
                if (count == columns.length) {
                    columns = Arrays.copyOf(columns, count * 2 + 4);
                    cells = Arrays.copyOf(cells, count * 2 + 4);
                }
                System.arraycopy(columns, place, columns, place + 1, count - place);
                System.arraycopy(cells, place, cells, place + 1, count - place);
                columns[place] = column;
                cells[place] = cell;
                count++;
                return 1;
            }

            Cell at(int column) {
                int place = Arrays.binarySearch(columns, 0, count, column);
                return place < 0 ? null : cells[place];
            }

            Row done() {
                return count == 0 ? null : new Row(Arrays.copyOf(columns, count), Arrays.copyOf(cells, count));
            }
        }

        private Row[][] blocks;
        private final Map<Row[], Boolean> own = new IdentityHashMap<>();
        private final Map<Integer, Open> open = new HashMap<>();
        private Open last;
        private int lastRow = -1;
        private int size;

        private Change(Grid from) {
            blocks = from.blocks.clone();
            size = from.size;
        }

        private Row[] block(int row) {
            int block = row / BLOCK;
            if (block >= blocks.length) {
                blocks = Arrays.copyOf(blocks, Math.max(block + 1, Math.min(blocks.length * 2, Area.ROWS / BLOCK)));
            }
            Row[] rows = blocks[block];
            if (rows == null || !own.containsKey(rows)) {
                rows = rows == null ? new Row[BLOCK] : rows.clone();
                own.put(rows, true);
                blocks[block] = rows;
            }
            return rows;
        }

        private Open open(int row) {
            if (row != lastRow) {
                last = open.computeIfAbsent(row, r -> new Open(r / BLOCK < blocks.length && blocks[r / BLOCK] != null ? blocks[r / BLOCK][r % BLOCK] : null));
                lastRow = row;
            }
            return last;
        }

        /** Puts a cell there, or takes away the one that is, for null. */
        void set(int row, int column, Cell cell) {
            size += open(row).set(column, cell);
        }

        Cell at(int row, int column) {
            return open(row).at(column);
        }

        private void put(int row, Row cells) {
            Row[] rows = block(row);
            size += (cells == null ? 0 : cells.columns.length) - (rows[row % BLOCK] == null ? 0 : rows[row % BLOCK].columns.length);
            rows[row % BLOCK] = cells;
        }

        int size() {
            return size;
        }

        Grid done() {
            open.forEach((row, cells) -> block(row)[row % BLOCK] = cells.done());
            return size == 0 ? EMPTY : new Grid(blocks, size);
        }
    }
}
