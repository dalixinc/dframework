package com.dframework.office.numeri;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Formulas against answers that are known. */
class FormulaTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        // Sums as people do them
        "=0.1+0.2 | 0.3", "=0.1+0.2=0.3 | TRUE", "=1.1*1.1 | 1.21", "=0.3-0.1-0.2 | 0", "=10/4 | 2.5", "=2+3*4 | 14", "=(2+3)*4 | 20", "=2^3^2 | 64", "=-2^2 | 4",
        "=0-2^2 | -4", "=2^-1 | 0.5", "=4^0.5 | 2", "=2^10 | 1024", "=50% | 0.5", "=200*10% | 20", "=--3 | 3", "=+3 | 3", "=1/3 | 0.333333333333333", "=2/3 | 0.666666666666667",
        "=1/3*3=1 | TRUE", "=1/3+1/3+1/3 | 1", "=1/3*3-1 | 0", "=19.99*3 | 59.97", "=1E3 | 1000", "=1.5e-3 | 0.0015", "=1E300*1E300 | #NUM!", "=12345678901234567890+1 | 12345678901234567891",
        "=10^30 | 1E+30", "=1/0 | #DIV/0!", "=0^-1 | #DIV/0!", "=(0-8)^0.5 | #NUM!",
        // Text, and one kind for another
        "=\"a\"&\"b\" | ab", "=\"say \"\"hi\"\"\" | say \"hi\"", "=A1&B1 | 1apple", "=\"n: \"&1/4 | n: 0.25", "=\"5\"+1 | 6", "=A4+1 | #VALUE!", "=TRUE+1 | 2", "=A5+1 | 1", "=A5&\"x\" | x", "=A5 | 0",
        // Comparing
        "=1<2 | TRUE", "=2<=2 | TRUE", "=1<>1 | FALSE", "=\"apple\"=\"APPLE\" | TRUE", "=\"a\"<\"B\" | TRUE", "=9<\"1\" | TRUE", "=A5=0 | TRUE", "=A5=\"\" | TRUE", "=\"z\"<TRUE | TRUE", "=1+1=2 | TRUE",
        // Adding up
        "=SUM(A1:A3) | 6", "=SUM(A1:A6) | 6", "=SUM(A1:A3,10,\"5\") | 21", "=SUM(A5:A5) | 0", "=SUM(A:A) | 6", "=SUM(2:2) | 46104.2", "=SUM(E1:E2) | #DIV/0!", "=SUM(C1:C2) | \u00a330.30",
        "=AVERAGE(A1:A4) | 2", "=AVERAGE(A4:A5) | #DIV/0!", "=MIN(A1:A6) | 1", "=MAX(A1:A6,2.5) | 3", "=MAX(B1:B3) | 0", "=COUNT(A1:A6) | 3", "=COUNTA(A1:A6) | 5", "=COUNTA(E1) | 1", "=COUNT(E1) | 0",
        "=ROUND(2.5) | 3", "=ROUND(-2.5) | -3", "=ROUND(1.005,2) | 1.01", "=ROUND(2.675,2) | 2.68", "=ROUND(1234,-2) | 1200", "=ROUND(1/3,2) | 0.33", "=ABS(-4.2) | 4.2",
        // Choosing
        "=IF(A1=1,\"yes\",\"no\") | yes", "=IF(A1>1,\"yes\") | FALSE", "=IF(TRUE,1,1/0) | 1", "=IF(FALSE,1/0,) | 0", "=IF(\"x\",1,2) | #VALUE!", "=AND(TRUE,1) | TRUE", "=AND(TRUE,0) | FALSE",
        "=OR(FALSE,A6) | TRUE", "=OR(FALSE,0) | FALSE", "=AND(A4:A5) | #VALUE!", "=NOT(FALSE) | TRUE", "=IFERROR(1/0,\"none\") | none", "=IFERROR(5,1/0) | 5", "=IFERROR(E1,7) | 7",
        "=SUMIF(A1:A6,\">1\") | 5", "=SUMIF(B1:B3,\"b*\",A1:A3) | 2", "=SUMIF(B1:B3,\"BANANA\",A1:A3) | 2", "=SUMIF(A1:A3,\"<>2\") | 4", "=SUMIF(A1:A3,2,C1:C1) | \u00a320.20",
        "=COUNTIF(A1:A6,\">=2\") | 2", "=COUNTIF(A1:A6,\"four\") | 1", "=COUNTIF(A1:A6,\"\") | 1", "=COUNTIF(A1:A6,\"<>\") | 5", "=COUNTIF(B1:B3,\"?????\") | 1", "=COUNTIF(A1:A6,TRUE) | 1",
        "=VLOOKUP(2,A1:B3,2,FALSE) | Banana", "=VLOOKUP(2.9,A1:B3,2) | Banana", "=VLOOKUP(9,A1:B3,2,FALSE) | #N/A", "=VLOOKUP(0,A1:B3,2) | #N/A", "=VLOOKUP(\"CHERRY\",B1:C3,1,FALSE) | cherry",
        "=VLOOKUP(\"ch*\",B1:C3,1,FALSE) | cherry", "=VLOOKUP(1,A1:B3,3,FALSE) | #REF!",
        // Text
        "=CONCAT(B1,\" \",A1:A3) | apple 123", "=LEFT(\"hello\",2) | he", "=LEFT(\"hello\") | h", "=RIGHT(\"hello\",3) | llo", "=RIGHT(\"hi\",9) | hi", "=MID(\"hello\",2,3) | ell", "=MID(\"hello\",9,3)&\"!\" | !",
        "=LEN(\"hello\") | 5", "=LEN(\"\uD83D\uDE00a\") | 2", "=LEFT(\"\uD83D\uDE00a\",1) | \uD83D\uDE00", "=UPPER(\"caf\u00e9\") | CAF\u00c9", "=LOWER(\"ABC\") | abc", "=TRIM(\"  a   b \") | a b", "=LEN(123) | 3",
        // Dates
        "=DATE(2026,12,30) | 2026-12-30", "=DATE(2026,13,1) | 2027-01-01", "=DATE(2026,3,0) | 2026-02-28", "=DATE(2024,2,29)+366 | 2025-03-01", "=D2-D1 | 29", "=D1+1 | 2026-02-01", "=YEAR(D1) | 2026",
        "=MONTH(D1) | 1", "=DAY(D1) | 31", "=TODAY() | 2026-12-30", "=NOW() | 2026-12-30 14:05", "=TODAY()-D1 | 333", "=DATE(26,1,1) | #VALUE!", "=YEAR(\"2026-05-06\") | 2026",
        // Money and percents keep how they look
        "=C1*2 | \u00a320.20", "=C1+C2 | \u00a330.30", "=C2/C1 | 2", "=C1*B4 | \u00a31.01", "=C2-C1 | \u00a310.10",
        // Names, and what isn't there
        "=NPV(1,2) | #NAME?", "=apple | #NAME?", "=Sheet9!A1 | #REF!", "=A1:A3 | #VALUE!", "=XFE1 | #REF!", "=A1048577 | #REF!", "=Sheet1!A2*2 | 4", "='Sheet1'!A2*2 | 4", "=#REF!+1 | #REF!", "= A1 + A2 | 3", "=sum(a1:a3) | 6", "=SUM(A3:A1) | 6"})
    void comesTo(String formula, String answer) throws SheetException {
        assertEquals(answer, Made.answer(formula), formula);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "=1+ | stops too soon", "=(1 | isn't closed", "=1) | too many", "=1 2 | missing before", "=* 2 | missing before", "=\"abc | closing quotation mark", "=SUM( | stops too soon", "=ROUND(1,2,3) | ROUND(number, places)",
        "=IF(1) | IF(test, then, otherwise)", "=1$ | can't read", "=A1 B1 | missing before"})
    void saysWhatIsWrong(String formula, String words) {
        SheetException wrong = assertThrows(SheetException.class, () -> Made.answer(formula));
        assertTrue(wrong.getMessage().contains(words), wrong.getMessage());
    }

    @Test
    void everyFunctionInTheBriefIsThere() {
        Set<String> wanted = new TreeSet<>(Set.of("SUM", "AVERAGE", "MIN", "MAX", "COUNT", "COUNTA", "ROUND", "ABS", "IF", "AND", "OR", "NOT", "IFERROR", "SUMIF", "COUNTIF",
                "VLOOKUP", "CONCAT", "LEFT", "RIGHT", "MID", "LEN", "UPPER", "LOWER", "TRIM", "TODAY", "NOW", "DATE", "YEAR", "MONTH", "DAY"));
        assertEquals(wanted, Functions.all().stream().map(Function::name).collect(Collectors.toCollection(TreeSet::new)));
        assertTrue(Functions.all().stream().allMatch(each -> each.how().startsWith(each.name() + "(") && !each.what().isBlank()));
    }

    @Test
    void aFormulaCannotGoTooDeepOrTooLong() throws SheetException {
        assertEquals("1", Made.answer("=" + "(".repeat(60) + "1" + ")".repeat(60)));
        assertThrows(SheetException.class, () -> Made.answer("=" + "(".repeat(5000) + "1" + ")".repeat(3000)));
        assertThrows(SheetException.class, () -> Made.answer("=" + "-".repeat(5000) + "1"));
        assertThrows(SheetException.class, () -> Made.answer("=" + "1+".repeat(5000) + "1"));
        assertEquals("4000", Made.answer("=1" + "+1".repeat(3999)));
        assertEquals("1.23", Made.answer("=" + "ROUND(".repeat(40) + "1.234" + ",2)".repeat(40)));   // each is worked out once
    }

    @Test
    void problemsAreInPlainWords() throws SheetException {
        Made made = new Made().type("A1", "=1/0", "A2", "=A1+1", "B1", "four", "B2", "=B1*2", "C1", "=SUMM(1)", "C2", "=Budget!A1", "D1", "=D1+1", "E1", "=VLOOKUP(5,A5:B9,1,FALSE)");
        assertEquals("This divides by zero, or by an empty cell.", made.why("A1"));
        assertEquals("In A1: This divides by zero, or by an empty cell.", made.why("A2"));
        assertEquals("This needs a number, and \u201cfour\u201d is text.", made.why("B2"));
        assertEquals("DNumeri has no function called SUMM.", made.why("C1"));
        assertEquals("There's no sheet called Budget.", made.why("C2"));
        assertTrue(made.why("D1").contains("refers to itself"));
        assertEquals("VLOOKUP didn't find \u201c5\u201d in the first column.", made.why("E1"));
    }
}
