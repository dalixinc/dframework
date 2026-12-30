package com.dframework.office.numeri;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * One sheet of a workbook. It never changes.
 *
 * @param widths        of the columns that aren't the usual width, in points
 * @param heights       of the rows that aren't the usual height, in points
 * @param columnFormats how a column looks where it has no cells of its own
 * @param rowFormats    the same for a row, which goes before its columns
 * @param frozenRows    how many rows stay at the top
 * @param frozenColumns how many columns stay at the left
 */
public record Sheet(String name, Grid grid, Map<Integer, Double> widths, Map<Integer, Double> heights, Map<Integer, CellFormat> columnFormats,
        Map<Integer, CellFormat> rowFormats, int frozenRows, int frozenColumns) {

    public static final double USUAL_WIDTH = 64;
    public static final double USUAL_HEIGHT = 15;
    /** The largest a row or column can be. */
    public static final double MOST_SIZE = 1000;
    public static final int LONGEST_NAME = 100;
    /** What a name can't have in it, so that other spreadsheets can open the file. */
    private static final String NOT_IN_NAMES = "[]*?:/\\";

    public Sheet {
        widths = kept(widths);
        heights = kept(heights);
        columnFormats = kept(columnFormats);
        rowFormats = kept(rowFormats);
    }

    private static <T> Map<Integer, T> kept(Map<Integer, T> map) {
        // One that's already kept is shared.
        return map.getClass() == KEPT ? map : Collections.unmodifiableMap(new TreeMap<>(map));
    }

    private static final Class<?> KEPT = Collections.unmodifiableMap(new TreeMap<>()).getClass();

    public static Sheet empty(String name) {
        return new Sheet(name, Grid.EMPTY, Map.of(), Map.of(), Map.of(), Map.of(), 0, 0);
    }

    /** What's wrong with a name for a sheet, or null if nothing is. */
    public static String wrongWith(String name) {
        if (name.isBlank()) {
            return "A sheet needs a name.";
        }
        if (name.length() > LONGEST_NAME) {
            return "That name is too long. The most is " + LONGEST_NAME + " characters.";
        }
        if (name.chars().anyMatch(c -> NOT_IN_NAMES.indexOf(c) >= 0 || c < ' ') || name.startsWith("'") || name.endsWith("'")) {
            return "A sheet's name can't have any of [ ] * ? : / \\ in it, or a ' at either end.";
        }
        return null;
    }

    public Sheet named(String other) {
        return new Sheet(other, grid, widths, heights, columnFormats, rowFormats, frozenRows, frozenColumns);
    }

    Sheet with(Grid other) {
        return other == grid ? this : new Sheet(name, other, widths, heights, columnFormats, rowFormats, frozenRows, frozenColumns);
    }

    Sheet sized(Map<Integer, Double> newWidths, Map<Integer, Double> newHeights) {
        return new Sheet(name, grid, newWidths, newHeights, columnFormats, rowFormats, frozenRows, frozenColumns);
    }

    Sheet looking(Map<Integer, CellFormat> columns, Map<Integer, CellFormat> rows) {
        return new Sheet(name, grid, widths, heights, columns, rows, frozenRows, frozenColumns);
    }

    Sheet frozen(int rows, int columns) {
        return new Sheet(name, grid, widths, heights, columnFormats, rowFormats, rows, columns);
    }

    /** What's in a cell. */
    public Content content(int row, int column) {
        Cell cell = grid.at(row, column);
        return cell == null ? Value.EMPTY : cell.content();
    }

    /** How a cell looks, whether or not there's anything in it. */
    public CellFormat format(int row, int column) {
        Cell cell = grid.at(row, column);
        return cell == null ? around(row, column) : cell.format();
    }

    /** How a cell looks when it has nothing of its own. */
    CellFormat around(int row, int column) {
        CellFormat ofRow = rowFormats.get(row);
        return ofRow != null ? ofRow : columnFormats.getOrDefault(column, CellFormat.USUAL);
    }

    /** Its name as a formula writes it, with quotes if it needs them. */
    public String quoted() {
        return Ref.quoted(name);
    }

    public double width(int column) {
        return widths.getOrDefault(column, USUAL_WIDTH);
    }

    public double height(int row) {
        return heights.getOrDefault(row, USUAL_HEIGHT);
    }
}
