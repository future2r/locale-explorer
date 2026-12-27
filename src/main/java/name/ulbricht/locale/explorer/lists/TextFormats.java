package name.ulbricht.locale.explorer.lists;

import java.text.ListFormat;
import java.text.MessageFormat;
import java.text.ParseException;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import name.ulbricht.locale.explorer.text.JavaCode;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Rows for the "Lists, text" category: list formats, message formats, case mapping and
/// `String.format`.
public final class TextFormats {

    /// The locales used for case mapping unless the toolbar locales are chosen.
    public static final List<Locale> CASE_LOCALES = Stream.of("und", "de", "tr", "az", "lt", "el", "nl")
            .map(Locale::forLanguageTag).toList();

    /// The patterns always shown in the `String.format` tab.
    public static final List<String> FORMAT_PATTERNS = List.of(
            "%1$,.2f", "%1$.3e", "%1$(,.2f", "%1$+,15.2f|", "%2$tA", "%2$tB", "%2$tc", "%2$tF %2$tT",
            "%3$S", "%4$,d", "%4$08d");

    private TextFormats() {
    }

    /// Splits user input into list items.
    ///
    /// @param text items separated by `|`
    /// @return the trimmed, non-empty items
    public static List<String> items(final String text) {
        return Arrays.stream(text.split("\\|")).map(String::strip).filter(item -> !item.isEmpty()).toList();
    }

    // --- ListFormat --------------------------------------------------------------------------

    /// Returns one row per combination of list type and style.
    ///
    /// A value is highlighted if [ListFormat#parse(String)] does not return the original items.
    ///
    /// @param items the items
    /// @return the rows; empty if there are no items, which [ListFormat#format(List)] rejects
    public static List<LocaleProperty> listRows(final List<String> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        final var rows = new ArrayList<LocaleProperty>();
        final var itemsCode = items.stream().map(JavaCode::string).collect(Collectors.joining(", ", "List.of(", ")"));
        for (final var type : ListFormat.Type.values()) {
            for (final var style : ListFormat.Style.values()) {
                rows.add(LocaleProperty.of("list.row", List.of(type.name(), style.name()),
                                locale -> ListFormat.getInstance(locale, type, style).format(items),
                                locale -> JavaCode.withLocale(locale,
                                        "var format = ListFormat.getInstance(locale, ListFormat.Type." + type
                                                + ", ListFormat.Style." + style + ");",
                                        "var text = format.format(" + itemsCode + ");",
                                        "format.parse(text);"))
                        .withHighlight(locale -> !roundTrips(ListFormat.getInstance(locale, type, style), items)));
            }
        }
        return rows;
    }

    private static boolean roundTrips(final ListFormat format, final List<String> items) {
        try {
            return format.parse(format.format(items)).equals(items);
        } catch (ParseException | RuntimeException _) {
            return false;
        }
    }

    // --- MessageFormat -----------------------------------------------------------------------

    /// Returns the rows for a message pattern.
    ///
    /// @param pattern  the pattern
    /// @param name     argument 0
    /// @param dateTime argument 1, passed as [Date]
    /// @param count    argument 2
    /// @return the rows
    /// @throws IllegalArgumentException if the pattern is invalid
    public static List<LocaleProperty> messageRows(final String pattern, final String name,
                                                   final ZonedDateTime dateTime, final long count) {
        new MessageFormat(pattern);
        final var date = Date.from(dateTime.toInstant());
        final Object[] arguments = {name, date, count};
        final var code = "new MessageFormat(" + JavaCode.string(pattern) + ", locale)";
        final var argumentsCode = "new Object[] {" + JavaCode.string(name) + ", Date.from(Instant.parse("
                + JavaCode.string(dateTime.toInstant().toString()) + ")), " + count + "L}";
        return List.of(
                LocaleProperty.of("message.result",
                        locale -> new MessageFormat(pattern, locale).format(arguments),
                        locale -> JavaCode.withLocale(locale, code + ".format(" + argumentsCode + ");")),
                LocaleProperty.of("message.toPattern",
                        locale -> new MessageFormat(pattern, locale).toPattern(),
                        locale -> JavaCode.withLocale(locale, code + ".toPattern();")),
                LocaleProperty.of("message.formats",
                        locale -> Arrays.stream(new MessageFormat(pattern, locale).getFormatsByArgumentIndex())
                                .map(format -> format == null ? "–" : format.getClass().getSimpleName())
                                .collect(Collectors.joining(" · ")),
                        locale -> JavaCode.withLocale(locale, code + ".getFormatsByArgumentIndex();")));
    }

    // --- Case mapping ------------------------------------------------------------------------

    /// Returns two rows per word: upper case and lower case.
    ///
    /// Values that differ from [Locale#ROOT] are highlighted; a changed length is shown in
    /// brackets.
    ///
    /// @param words the words
    /// @return the rows
    public static List<LocaleProperty> caseRows(final List<String> words) {
        final var rows = new ArrayList<LocaleProperty>();
        for (final var word : words) {
            rows.add(caseRow(word, true));
            rows.add(caseRow(word, false));
        }
        return rows;
    }

    private static LocaleProperty caseRow(final String word, final boolean upper) {
        final var method = upper ? "toUpperCase" : "toLowerCase";
        return LocaleProperty.literal(word + "  ·  " + method,
                        locale -> withLength(word, map(word, upper, locale)),
                        locale -> JavaCode.withLocale(locale, JavaCode.string(word) + "." + method + "(locale);"))
                .withHighlight(locale -> !map(word, upper, locale).equals(map(word, upper, Locale.ROOT)));
    }

    private static String map(final String word, final boolean upper, final Locale locale) {
        return upper ? word.toUpperCase(locale) : word.toLowerCase(locale);
    }

    private static String withLength(final String original, final String mapped) {
        return mapped.length() == original.length()
                ? mapped
                : mapped + "   [" + original.length() + " → " + mapped.length() + "]";
    }

    // --- String.format -----------------------------------------------------------------------

    /// Largest width or precision accepted in a format string, see [#formatError].
    public static final int MAX_FORMAT_SIZE = 1000;

    /// A format specifier with optional argument index, flags, width (group 1) and precision (group 2).
    private static final Pattern FORMAT_SPECIFIER =
            Pattern.compile("%(?:\\d+\\$)?[-#+ 0,(<]*(\\d+)?(?:\\.(\\d+))?[a-zA-Z%]");

    /// Checks a format string against the arguments used by [#formatRows].
    ///
    /// @param pattern  the format string
    /// @param value    argument 1, a floating-point number
    /// @param dateTime argument 2
    /// @param text     argument 3
    /// @param number   argument 4, an integer
    /// @return the error message, or empty if the format string is valid for these arguments
    public static Optional<String> formatError(final String pattern, final double value, final ZonedDateTime dateTime,
                                               final String text, final long number) {
        // A width or precision such as %.999999999f would build a giant string or run out of memory.
        final var oversized = FORMAT_SPECIFIER.matcher(pattern).results()
                .filter(specifier -> isTooLarge(specifier.group(1)) || isTooLarge(specifier.group(2)))
                .findFirst();
        if (oversized.isPresent()) {
            return Optional.of("width or precision above " + MAX_FORMAT_SIZE + ": " + oversized.get().group());
        }
        try {
            String.format(Locale.ROOT, pattern, value, dateTime, text, number);
            return Optional.empty();
        } catch (final IllegalFormatException e) {
            return Optional.of(e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()));
        }
    }

    private static boolean isTooLarge(final String digits) {
        if (digits == null) {
            return false;
        }
        // leading zeros do not make a number larger: %.0001f has precision 1
        final var significant = digits.replaceFirst("^0+(?=.)", "");
        // the length is checked first, as the number may not fit into an int
        return significant.length() > 4 || Integer.parseInt(significant) > MAX_FORMAT_SIZE;
    }

    /// Returns one row per pattern for `String.format(locale, pattern, value, dateTime, text, number)`.
    ///
    /// @param patterns the patterns
    /// @param value    argument 1, a floating-point number
    /// @param dateTime argument 2
    /// @param text     argument 3
    /// @param number   argument 4, an integer
    /// @return the rows
    public static List<LocaleProperty> formatRows(final List<String> patterns, final double value,
                                                  final ZonedDateTime dateTime,
                                                  final String text, final long number) {
        final Object[] arguments = {value, dateTime, text, number};
        final var argumentsCode = value + ", zonedDateTime, " + JavaCode.string(text) + ", " + number + "L";
        return patterns.stream()
                .map(pattern -> LocaleProperty.literal(pattern,
                        locale -> String.format(locale, pattern, arguments),
                        locale -> JavaCode.withLocale(locale,
                                JavaCode.zonedDateTime(dateTime),
                                "String.format(locale, " + JavaCode.string(pattern) + ", " + argumentsCode + ");")))
                .toList();
    }
}
