package name.ulbricht.locale.explorer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Locale.FilteringMode;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.locale.explorer.calendar.Chronologies;
import name.ulbricht.locale.explorer.calendar.MonthSheet;
import name.ulbricht.locale.explorer.calendar.WeekRules;
import name.ulbricht.locale.explorer.currency.Currencies;
import name.ulbricht.locale.explorer.datetime.DateTimeFormats;
import name.ulbricht.locale.explorer.datetime.DateTimeNames;
import name.ulbricht.locale.explorer.datetime.DateTimeParsing;
import name.ulbricht.locale.explorer.datetime.LegacyDateFormats;
import name.ulbricht.locale.explorer.datetime.TemporalKind;
import name.ulbricht.locale.explorer.lists.TextFormats;
import name.ulbricht.locale.explorer.locale.LocaleDetails;
import name.ulbricht.locale.explorer.locale.LocaleExtensions;
import name.ulbricht.locale.explorer.locale.LocaleMatching;
import name.ulbricht.locale.explorer.number.NumberFormats;
import name.ulbricht.locale.explorer.number.NumberOptions;
import name.ulbricht.locale.explorer.sorting.TextCollation;
import name.ulbricht.locale.explorer.system.SystemInfo;
import name.ulbricht.locale.explorer.text.Fact;
import name.ulbricht.locale.explorer.text.LocaleProperty;
import name.ulbricht.locale.explorer.text.Locales;
import name.ulbricht.locale.explorer.zone.TimeZones;

/// Compiles the Java code shown in the code panel, so that every snippet a user copies compiles.
///
/// The snippets are compiled with `javac` of the running JDK in a separate process.
class SnippetCompileTest {

    private static final List<Locale> LOCALES = List.of(
            Locale.forLanguageTag("de-DE"), Locale.forLanguageTag("ar-EG"),
            Locale.forLanguageTag("ja-JP-u-ca-japanese"));

    private static final String IMPORTS = """
            import java.lang.management.*;
            import java.math.*;
            import java.nio.charset.*;
            import java.text.*;
            import java.time.*;
            import java.time.chrono.*;
            import java.time.format.*;
            import java.time.temporal.*;
            import java.time.zone.*;
            import java.util.*;
            import java.util.stream.*;
            """;

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final ZonedDateTime DATE_TIME = ZonedDateTime.of(2026, 11, 24, 14, 35, 7, 0, BERLIN);

    @Test
    void snippetsCompile(final @TempDir Path directory) throws IOException, InterruptedException {
        final var snippets = snippets();
        final var file = directory.resolve("Snippets.java");
        Files.writeString(file, source(snippets), StandardCharsets.UTF_8);

        final var javac = Path.of(System.getProperty("java.home"), "bin", "javac").toString();
        final var process = new ProcessBuilder(javac, "-encoding", "UTF-8", "-proc:none", "-d", directory.toString(),
                file.toString())
                .redirectErrorStream(true)
                .start();
        // reading the whole output waits until javac has ended
        final var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        process.waitFor();
        assertEquals(0, process.exitValue(), snippets.size() + " snippets, javac output:\n" + output);
    }

    /// A class with one method per snippet.
    private static String source(final List<String> snippets) {
        final var source = new StringBuilder(IMPORTS).append("class Snippets {\n");
        for (var i = 0; i < snippets.size(); i++) {
            source.append("static void s").append(i).append("() throws Exception {\n")
                    .append(snippets.get(i)).append("\n}\n");
        }
        return source.append("}\n").toString();
    }

    private static List<String> snippets() {
        final var snippets = new ArrayList<String>();
        final var rows = Stream.of(localeRows(), dateTimeRows(), calendarRows(), zoneRows(), numberRows(),
                currencyRows(), textRows(), sortingRows()).flatMap(List::stream).toList();
        for (final var row : rows) {
            for (final var locale : LOCALES) {
                snippets.add(row.code().apply(locale));
            }
        }
        facts().forEach(fact -> snippets.add(fact.code()));
        SystemInfo.EXPERIMENTS.forEach(experiment -> snippets.add(experiment.code()));
        snippets.add(MonthSheet.code(YearMonth.of(2026, 11), Locale.GERMANY));
        snippets.addAll(matchingSnippets());
        snippets.addAll(nameSnippets());
        return snippets;
    }

    // --- Rows with code for each locale --------------------------------------------------

    private static List<LocaleProperty> localeRows() {
        final var rows = new ArrayList<LocaleProperty>();
        rows.addAll(LocaleDetails.rows(Locale.GERMAN));
        rows.addAll(LocaleExtensions.previewRows(DATE_TIME));
        return rows;
    }

    private static List<LocaleProperty> dateTimeRows() {
        final var rows = new ArrayList<LocaleProperty>();
        for (final var kind : TemporalKind.values()) {
            rows.addAll(DateTimeFormats.styleRows(DATE_TIME, kind, true, true));
        }
        rows.addAll(DateTimeFormats.skeletonRows(DATE_TIME, List.of("yMMMd", "jm")));
        rows.addAll(DateTimeFormats.patternRows(DATE_TIME, "EEEE, d. MMMM y"));
        for (final var parser : DateTimeParsing.Parser.standard()) {
            rows.addAll(DateTimeParsing.rows("24.11.26", parser, ResolverStyle.SMART, DATE_TIME));
        }
        rows.addAll(LegacyDateFormats.rows(DATE_TIME));
        return rows;
    }

    private static List<LocaleProperty> calendarRows() {
        final var date = DATE_TIME.toLocalDate();
        final var rows = new ArrayList<LocaleProperty>();
        rows.addAll(Chronologies.rows(date));
        rows.addAll(WeekRules.rows(date));
        rows.addAll(WeekRules.turnOfYearRows(2026, Locale.GERMAN));
        return rows;
    }

    private static List<LocaleProperty> zoneRows() {
        final var rows = new ArrayList<LocaleProperty>();
        rows.addAll(TimeZones.nameRows(BERLIN, 2026));
        rows.addAll(TimeZones.worldClockRows(List.of(BERLIN, ZoneId.of("Asia/Kolkata")), DATE_TIME.toInstant()));
        return rows;
    }

    private static List<LocaleProperty> numberRows() {
        final var number = new BigDecimal("-1234567.891");
        final var rows = new ArrayList<LocaleProperty>();
        rows.addAll(NumberFormats.formatRows(number, NumberOptions.DEFAULT));
        rows.addAll(NumberFormats.symbolRows());
        rows.addAll(NumberFormats.patternRows(number, "#,##0.00", false));
        rows.addAll(NumberFormats.compactRows(1));
        rows.addAll(NumberFormats.numberingRows(new BigDecimal("1234.5")));
        for (final var kind : NumberFormats.Kind.values()) {
            rows.addAll(NumberFormats.parseRows("1.234,5", kind, false, false));
        }
        return rows;
    }

    private static List<LocaleProperty> currencyRows() {
        final var rows = new ArrayList<LocaleProperty>();
        rows.addAll(Currencies.formatRows(new BigDecimal("-1234.567"), Currency.getInstance("EUR"), 2));
        rows.addAll(Currencies.localeCurrencyRows(Locale.GERMAN));
        rows.addAll(Currencies.symbolRows(List.of("EUR", "USD")));
        return rows;
    }

    private static List<LocaleProperty> textRows() {
        final var rows = new ArrayList<LocaleProperty>();
        rows.addAll(TextFormats.listRows(List.of("Äpfel", "Birnen")));
        rows.addAll(TextFormats.messageRows("{0} hat {1,number,integer} Dateien.", "Anna", DATE_TIME, 3));
        rows.addAll(TextFormats.caseRows(List.of("title", "ǅ")));
        rows.addAll(TextFormats.formatRows(TextFormats.FORMAT_PATTERNS, -1234.5, DATE_TIME, "Text", 42));
        return rows;
    }

    private static List<LocaleProperty> sortingRows() {
        final var decomposition = TextCollation.DECOMPOSITIONS.getFirst();
        final var rows = new ArrayList<LocaleProperty>();
        rows.addAll(TextCollation.sortRows(List.of("a", "ä", "z"), TextCollation.STRENGTHS.getFirst(),
                decomposition, Locale.GERMAN));
        rows.addAll(TextCollation.compareRows("a", "ä", decomposition));
        rows.addAll(TextCollation.boundaryRows("Er kam. Schön?"));
        return rows;
    }

    // --- Code that does not depend on the compared locales -------------------------------

    private static List<Fact> facts() {
        final var instant = DATE_TIME.toInstant();
        final var facts = new ArrayList<Fact>();
        facts.addAll(SystemInfo.runtimeFacts());
        facts.addAll(SystemInfo.defaultFacts());
        facts.addAll(SystemInfo.availabilityFacts(Locale.forLanguageTag("de-DE-u-nu-arab")));
        facts.addAll(TimeZones.ruleFacts(BERLIN, instant));
        facts.addAll(TimeZones.transitionFacts(BERLIN, instant, 3));
        facts.addAll(TimeZones.resolutionFacts(LocalDateTime.of(2027, 3, 28, 2, 30), BERLIN));
        facts.addAll(TextCollation.plainComparisons("a", "ä"));
        facts.addAll(TextCollation.normalizationFacts("é"));
        return facts;
    }

    private static List<String> matchingSnippets() {
        return Stream.of(Locales.AVAILABLE_CODE, Locales.listCode(List.of()), Locales.listCode(LOCALES))
                .map(candidates -> LocaleMatching.code("de, en;q=0.5", candidates,
                        FilteringMode.AUTOSELECT_FILTERING))
                .toList();
    }

    private static List<String> nameSnippets() {
        final var snippets = new ArrayList<String>();
        for (final var kind : DateTimeNames.Kind.values()) {
            for (final var sample : kind.samples()) {
                snippets.add(kind.code(sample, DateTimeNames.STYLES.getFirst(), Locale.GERMAN));
            }
        }
        return snippets;
    }
}
