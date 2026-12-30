package com.dframework.office.numeri;

import java.util.ArrayList;
import java.util.List;

/**
 * Cells that were copied. Another program gets their text, with tabs between the columns, and DNumeri gets all of them.
 *
 * @param sheet  the name of the sheet they're from, for formulas
 * @param grid   the cells, in their old places
 * @param values what they came to, in the same places
 */
public record Clip(String sheet, Area from, Grid grid, Grid values) {

    /** Rows of text, from another program. A field with a tab or a line in it has quotation marks round it. */
    static List<List<String>> rows(String text) throws SheetException {
        return Csv.fields(text.endsWith("\n") ? text : text + "\n", '\t', '"');
    }

    /** Text for another program. */
    static String text(List<List<String>> rows) {
        StringBuilder all = new StringBuilder();
        for (List<String> row : rows) {
            List<String> fields = new ArrayList<>();
            for (String each : row) {
                boolean quoted = each.indexOf('\t') >= 0 || each.indexOf('\n') >= 0 || each.startsWith("\"");
                fields.add(quoted ? "\"" + each.replace("\"", "\"\"") + "\"" : each);
            }
            all.append(String.join("\t", fields)).append('\n');
        }
        return all.toString();
    }
}
