package name.ulbricht.locale.explorer.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import name.ulbricht.locale.explorer.text.Locales;

class LocaleConverterTest {

    private final LocaleConverter converter = new LocaleConverter(Locale.GERMAN);

    @Test
    void shownTextsAreReadBack() {
        assertEquals("ja-JP · Japanisch (Japan)", this.converter.toString(Locale.JAPAN));
        for (final var locale : Locales.available()) {
            assertEquals(locale.toLanguageTag(),
                    this.converter.fromString(this.converter.toString(locale)).toLanguageTag());
        }
    }

    @Test
    void typedTagsMayHaveExtensionsAndSpaces() {
        assertEquals(Locale.forLanguageTag("ar-EG-u-nu-latn"), this.converter.fromString("  ar-EG-u-nu-latn "));
        assertEquals(Locale.forLanguageTag("ckb-IQ"), this.converter.fromString("ckb-IQ"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "!", "· Japanisch", "und", "german", "Deutsch", "test-DE"})
    void otherTextsAreNoLocale(final String text) {
        assertNull(this.converter.fromString(text));
    }
}
