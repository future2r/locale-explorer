package name.ulbricht.locale.explorer.text;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/// Derives the writing direction of a [Locale] or of a text formatted for it.
///
/// Java has no public API for this, so the direction is derived from the script subtag if
/// present, otherwise from the usual script of the language in the region for a selection of
/// regions where it differs, otherwise from the language alone.
///
/// The direction of the locale is not always that of the texts the JDK returns for it: for a few
/// locales these are in another script, for example in Arabic script for `sd-IN` and in Gurmukhi for
/// `pa-PK`. So texts are displayed in the direction of [#isRightToLeft(String, Locale)].
public final class TextDirection {

    private static final Set<String> RTL_SCRIPTS = Set.of(
            "Adlm", "Arab", "Hebr", "Mand", "Nkoo", "Rohg", "Samr", "Syrc", "Thaa");

    private static final Set<String> RTL_LANGUAGES = Set.of(
            "ar", "ckb", "dv", "fa", "he", "iw", "ks", "lrc", "mzn", "nqo", "ps", "sd", "syr",
            "ug", "ur", "yi");

    /// A selection of language and region combinations whose usual script (CLDR likely
    /// subtags) has a different direction than that of the language alone, for example Punjabi
    /// in Pakistan written in Arabic script or Sindhi in India written in Devanagari.
    private static final Map<String, String> REGIONAL_SCRIPTS = Map.ofEntries(
            Map.entry("pa-PK", "Arab"),
            Map.entry("sd-IN", "Deva"),
            Map.entry("uz-AF", "Arab"),
            Map.entry("az-IR", "Arab"),
            Map.entry("az-IQ", "Arab"),
            Map.entry("kk-CN", "Arab"),
            Map.entry("ky-CN", "Arab"),
            Map.entry("tk-AF", "Arab"),
            Map.entry("tk-IR", "Arab"),
            Map.entry("ms-CC", "Arab"),
            Map.entry("ug-KZ", "Cyrl"),
            Map.entry("ug-MN", "Cyrl"));

    private TextDirection() {
    }

    /// Returns `true` if text in the given locale is written right to left.
    ///
    /// @param locale the locale to check
    /// @return whether the locale is written right to left
    public static boolean isRightToLeft(final Locale locale) {
        var script = locale.getScript();
        if (script.isEmpty()) {
            script = REGIONAL_SCRIPTS.getOrDefault(locale.getLanguage() + "-" + locale.getCountry(), "");
        }
        if (!script.isEmpty()) {
            return RTL_SCRIPTS.contains(script);
        }
        return RTL_LANGUAGES.contains(locale.getLanguage());
    }

    /// Returns `true` if a text formatted for a locale has to be displayed right to left.
    ///
    /// A text with letters of one direction only has that direction. Other texts, such as numbers or
    /// mixed ones, follow the script the JDK uses for the locale, that is, the direction of the
    /// name of its language, or else the direction of the locale.
    ///
    /// @param text   the text, may be `null`
    /// @param locale the locale the text was formatted for
    /// @return whether to display the text right to left
    public static boolean isRightToLeft(final String text, final Locale locale) {
        return direction(text)
                .or(() -> direction(locale.getDisplayLanguage(locale)))
                .orElseGet(() -> isRightToLeft(locale));
    }

    /// Returns whether the letters of a text are written right to left, or empty if there are none
    /// or letters of both directions.
    private static Optional<Boolean> direction(final String text) {
        if (text == null) {
            return Optional.empty();
        }
        final var directions = text.codePoints().filter(Character::isLetter)
                .mapToObj(TextDirection::isRightToLeftLetter).distinct().toList();
        return directions.size() == 1 ? Optional.of(directions.getFirst()) : Optional.empty();
    }

    private static boolean isRightToLeftLetter(final int codePoint) {
        final var directionality = Character.getDirectionality(codePoint);
        return directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT
                || directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC;
    }
}
