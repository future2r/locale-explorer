package name.ulbricht.locale.explorer.datetime;

import java.time.ZonedDateTime;
import java.time.chrono.Chronology;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

import name.ulbricht.locale.explorer.text.JavaCode;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Rows for localized format styles, skeletons and patterns.
public final class DateTimeFormats {

    /// The format styles from short to full.
    public static final List<FormatStyle> STYLES =
            List.of(FormatStyle.SHORT, FormatStyle.MEDIUM, FormatStyle.LONG, FormatStyle.FULL);

    /// A pattern letter combination for the reference table.
    ///
    /// @param pattern        the pattern
    /// @param descriptionKey the message key of its explanation
    public record Letter(String pattern, String descriptionKey) {
    }

    /// The pattern letters shown in the reference table.
    public static final List<Letter> LETTERS = List.of(
            new Letter("G", "letter.era"), new Letter("GGGG", "letter.era"),
            new Letter("u", "letter.year"), new Letter("y", "letter.yearOfEra"),
            new Letter("Y", "letter.weekBasedYear"),
            new Letter("QQQ", "letter.quarter"), new Letter("QQQQ", "letter.quarter"),
            new Letter("M", "letter.month"), new Letter("MMM", "letter.month"), new Letter("MMMM", "letter.month"),
            new Letter("L", "letter.monthStandalone"), new Letter("LLL", "letter.monthStandalone"),
            new Letter("LLLL", "letter.monthStandalone"),
            new Letter("w", "letter.weekOfYear"), new Letter("W", "letter.weekOfMonth"),
            new Letter("D", "letter.dayOfYear"),
            new Letter("E", "letter.dayOfWeek"), new Letter("EEEE", "letter.dayOfWeek"),
            new Letter("e", "letter.localDayOfWeek"), new Letter("c", "letter.localDayOfWeekStandalone"),
            new Letter("a", "letter.amPm"), new Letter("B", "letter.dayPeriod"), new Letter("BBBB", "letter.dayPeriod"),
            new Letter("h", "letter.hour12"), new Letter("H", "letter.hour24"),
            new Letter("z", "letter.zoneName"), new Letter("zzzz", "letter.zoneName"),
            new Letter("v", "letter.genericZoneName"), new Letter("vvvv", "letter.genericZoneName"),
            new Letter("O", "letter.localizedOffset"), new Letter("OOOO", "letter.localizedOffset"),
            new Letter("VV", "letter.zoneId"), new Letter("XXX", "letter.isoOffset"));

    private DateTimeFormats() {
    }

    /// Rows for the localized date and time styles.
    ///
    /// @param dateTime     the date-time to format
    /// @param kind         the type the date-time is converted to before formatting
    /// @param matrix       `true` for all combinations of date and time style, `false` for date
    ///                     and time separately
    /// @param withPatterns `true` to add a row with the pattern after each style
    /// @return the rows
    public static List<LocaleProperty> styleRows(final ZonedDateTime dateTime, final TemporalKind kind,
                                                 final boolean matrix, final boolean withPatterns) {
        final var temporal = kind.from(dateTime);
        final var rows = new ArrayList<LocaleProperty>();
        for (final var style : matrix ? combinedStyles() : separateStyles()) {
            rows.add(LocaleProperty.of(style.labelKey(), style.names(),
                    locale -> style.formatter().localizedBy(locale).format(temporal),
                    locale -> code(dateTime, locale,
                            "DateTimeFormatter." + style.factoryCode(),
                            "        .localizedBy(locale)",
                            "        .format(" + kind.expression() + ");")));
            if (withPatterns) {
                rows.add(stylePatternRow(style.date(), style.time()));
            }
        }
        return rows;
    }

    private static List<LocalizedStyle> combinedStyles() {
        return STYLES.stream()
                .flatMap(date -> STYLES.stream().map(time -> LocalizedStyle.ofDateTime(date, time)))
                .toList();
    }

    private static List<LocalizedStyle> separateStyles() {
        return Stream.concat(STYLES.stream().map(LocalizedStyle::ofDate), STYLES.stream().map(LocalizedStyle::ofTime))
                .toList();
    }

    /// A date style, a time style or both.
    ///
    /// @param labelKey    the message key of the label; its arguments are [#names]
    /// @param date        the date style, or `null`
    /// @param time        the time style, or `null`
    /// @param formatter   the formatter, not yet localized
    /// @param factoryCode the call of [DateTimeFormatter] that creates the formatter
    private record LocalizedStyle(String labelKey, FormatStyle date, FormatStyle time, DateTimeFormatter formatter,
                                  String factoryCode) {

        static LocalizedStyle ofDate(final FormatStyle date) {
            return new LocalizedStyle("datetime.row.date", date, null, DateTimeFormatter.ofLocalizedDate(date),
                    "ofLocalizedDate(FormatStyle." + date + ")");
        }

        static LocalizedStyle ofTime(final FormatStyle time) {
            return new LocalizedStyle("datetime.row.time", null, time, DateTimeFormatter.ofLocalizedTime(time),
                    "ofLocalizedTime(FormatStyle." + time + ")");
        }

        static LocalizedStyle ofDateTime(final FormatStyle date, final FormatStyle time) {
            return new LocalizedStyle("datetime.row.dateTime", date, time,
                    DateTimeFormatter.ofLocalizedDateTime(date, time),
                    "ofLocalizedDateTime(FormatStyle." + date + ", FormatStyle." + time + ")");
        }

        List<String> names() {
            return Stream.of(this.date, this.time).filter(Objects::nonNull).map(FormatStyle::name).toList();
        }
    }

    private static LocaleProperty stylePatternRow(final FormatStyle date, final FormatStyle time) {
        return LocaleProperty.of("datetime.row.pattern",
                locale -> DateTimeFormatterBuilder.getLocalizedDateTimePattern(
                        date, time, Chronology.ofLocale(locale), locale),
                locale -> JavaCode.withLocale(locale,
                        "DateTimeFormatterBuilder.getLocalizedDateTimePattern(",
                        "        " + styleCode(date) + ", " + styleCode(time)
                                + ", Chronology.ofLocale(locale), locale);"));
    }

    private static String styleCode(final FormatStyle style) {
        return style == null ? "null" : "FormatStyle." + style;
    }

    /// Rows for localized skeletons, each followed by the resulting pattern.
    ///
    /// @param dateTime  the date-time to format
    /// @param skeletons the skeletons, for example `yMMMEd`
    /// @return the rows
    /// @see DateTimeFormatter#ofLocalizedPattern(String)
    public static List<LocaleProperty> skeletonRows(final ZonedDateTime dateTime, final List<String> skeletons) {
        final var rows = new ArrayList<LocaleProperty>();
        for (final var skeleton : skeletons) {
            rows.add(LocaleProperty.literal(skeleton,
                    locale -> DateTimeFormatter.ofLocalizedPattern(skeleton).localizedBy(locale).format(dateTime),
                    locale -> code(dateTime, locale,
                            "DateTimeFormatter.ofLocalizedPattern(" + JavaCode.string(skeleton) + ")",
                            "        .localizedBy(locale)",
                            "        .format(zonedDateTime);")));
            rows.add(LocaleProperty.of("datetime.row.pattern",
                    locale -> DateTimeFormatterBuilder.getLocalizedDateTimePattern(
                            skeleton, Chronology.ofLocale(locale), locale),
                    locale -> JavaCode.withLocale(locale,
                            "DateTimeFormatterBuilder.getLocalizedDateTimePattern(",
                            "        " + JavaCode.string(skeleton) + ", Chronology.ofLocale(locale), locale);")));
        }
        return rows;
    }

    /// Rows for a custom pattern followed by the pattern letter reference.
    ///
    /// @param dateTime the date-time to format
    /// @param pattern  the custom pattern, or `null` to show only the reference
    /// @return the rows
    /// @see DateTimeFormatter#ofPattern(String)
    public static List<LocaleProperty> patternRows(final ZonedDateTime dateTime, final String pattern) {
        final var rows = new ArrayList<LocaleProperty>();
        if (pattern != null && !pattern.isEmpty()) {
            rows.add(patternRow(dateTime, pattern, null));
        }
        for (final var letter : LETTERS) {
            rows.add(patternRow(dateTime, letter.pattern(), letter.descriptionKey()));
        }
        return rows;
    }

    private static LocaleProperty patternRow(final ZonedDateTime dateTime, final String pattern,
                                             final String descriptionKey) {
        final var formatter = DateTimeFormatter.ofPattern(pattern);
        return LocaleProperty.literal(pattern, descriptionKey,
                locale -> formatter.localizedBy(locale).format(dateTime),
                locale -> code(dateTime, locale,
                        "DateTimeFormatter.ofPattern(" + JavaCode.string(pattern) + ")",
                        "        .localizedBy(locale)",
                        "        .format(zonedDateTime);"));
    }

    static String code(final ZonedDateTime dateTime, final Locale locale, final String... lines) {
        final var all = new ArrayList<String>();
        all.add(JavaCode.zonedDateTime(dateTime));
        all.addAll(List.of(lines));
        return JavaCode.withLocale(locale, all.toArray(String[]::new));
    }
}
