package name.ulbricht.locale.explorer.ui;

import java.util.Locale;

import javafx.util.StringConverter;

/// Shows a locale as `tag · name`, with the name in the UI language.
///
/// When parsing, everything up to the first space is taken as the language tag, so both
/// `de-CH` and `de-CH · German (Switzerland)` work. Only language codes of two or three letters
/// are accepted: longer ones are well-formed but not in use, so `german` is a language name typed
/// by mistake.
final class LocaleConverter extends StringConverter<Locale> {

    private static final String SEPARATOR = " · ";
    private static final int MAX_LANGUAGE_LENGTH = 3;

    private final Locale displayLocale;

    LocaleConverter(final Locale displayLocale) {
        this.displayLocale = displayLocale;
    }

    @Override
    public String toString(final Locale locale) {
        if (locale == null) {
            return "";
        }
        return locale.toLanguageTag() + SEPARATOR + locale.getDisplayName(this.displayLocale);
    }

    @Override
    public Locale fromString(final String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        final var tag = text.strip().split("\\s+", 2)[0];
        final var locale = Locale.forLanguageTag(tag);
        final var language = locale.getLanguage();
        return language.isEmpty() || language.length() > MAX_LANGUAGE_LENGTH ? null : locale;
    }
}
