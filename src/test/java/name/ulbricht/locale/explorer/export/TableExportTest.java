package name.ulbricht.locale.explorer.export;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class TableExportTest {

    private static final TableExport.Table TABLE = new TableExport.Table(
            List.of("Format", "de-DE"),
            List.of(List.of("Zahl", "1.234,5"), List.of("Muster", "#,##0.00;(a|b)"), List.of("Code", "a\nb \"c\"")));

    @Test
    void csvFilesStartWithAByteOrderMark() {
        final var tables = List.of(new TableExport.Table(List.of("a"), List.of(List.of("ä"))));
        assertEquals("\uFEFF" + TableExport.csv(tables), TableExport.csvFile(tables));
    }

    @Test
    void markdownEscapesPipesAndLineBreaks() {
        assertEquals("""
                # Zahlen · Formate

                | Format | de-DE |
                |---|---|
                | Zahl | 1.234,5 |
                | Muster | #,##0.00;(a\\|b) |
                | Code | a ⏎ b "c" |
                """, TableExport.markdown("Zahlen · Formate", List.of(TABLE)));
    }

    @Test
    void csvQuotesWhereNeeded() {
        assertEquals("Format,de-DE\r\nZahl,\"1.234,5\"\r\nMuster,\"#,##0.00;(a|b)\"\r\nCode,\"a\nb \"\"c\"\"\"\r\n",
                TableExport.csv(List.of(TABLE)));
    }

    @Test
    void severalTablesAreSeparated() {
        final var small = new TableExport.Table(List.of("A"), List.of(List.of("1")));
        assertEquals("A\r\n1\r\n\r\nA\r\n1\r\n", TableExport.csv(List.of(small, small)));
        assertEquals("# T\n\n| A |\n|---|\n| 1 |\n\n| A |\n|---|\n| 1 |\n",
                TableExport.markdown("T", List.of(small, small)));
    }

    @Test
    void csvKeepsSpreadsheetsFromReadingFormulas() {
        assertEquals("'= Apfel", TableExport.neutralizeFormula("= Apfel"));
        assertEquals("'-u-nu-arab", TableExport.neutralizeFormula("-u-nu-arab"));
        assertEquals("'@SUM(A1)", TableExport.neutralizeFormula("@SUM(A1)"));
        assertEquals("-1,234.5", TableExport.neutralizeFormula("-1,234.5"));
        assertEquals("+49", TableExport.neutralizeFormula("+49"));
        assertEquals("", TableExport.neutralizeFormula(""));
        assertEquals("-1.235E6", TableExport.neutralizeFormula("-1.235E6"));
        assertEquals("-1,23457E-6", TableExport.neutralizeFormula("-1,23457E-6"));
        assertEquals("'\t=1+1", TableExport.neutralizeFormula("\t=1+1"));
        for (final var amount : List.of("-5 EUR", "-1.234,50 EUR", "-1 Mio.", "-1,5 Mio. €", "-5 US$", "-1K",
                "+5 EUR")) {
            assertEquals(amount, TableExport.neutralizeFormula(amount));
        }
        for (final var formula : List.of("-5+SUM(A1)", "-5 A1", "-5*B", "-SUM(A1)", "-cmd|' /C calc'!A0", "-EUR 5",
                "-5 EUR;A1", "-5!A")) {
            assertEquals("'" + formula, TableExport.neutralizeFormula(formula));
        }
        assertEquals("-१.२E-६", TableExport.neutralizeFormula("-१.२E-६"));
        assertEquals("-1,235Е-6", TableExport.neutralizeFormula("-1,235Е-6"));
    }
}
