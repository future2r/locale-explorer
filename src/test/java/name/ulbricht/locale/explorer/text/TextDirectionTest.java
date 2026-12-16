package name.ulbricht.locale.explorer.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TextDirectionTest {

    @ParameterizedTest
    @CsvSource({
        "de-DE, false",
        "en-US, false",
        "zh-Hans-CN, false",
        "ar, true",
        "ar-EG, true",
        "he-IL, true",
        "fa-IR, true",
        "ur-PK, true",
        "pa-Arab-PK, true",
        "pa-Guru-IN, false",
        "sd-Deva-IN, false",
        "az-Arab, true",
        "pa-PK, true",
        "pa-IN, false",
        "sd-PK, true",
        "sd-IN, false",
        "uz-AF, true",
        "az-IR, true",
        "kk-CN, true",
        "ky-CN, true",
        "tk-AF, true",
        "tk-IR, true",
        "az-IQ, true",
        "ms-CC, true",
        "ug-MN, false",
        "ug-KZ, false",
        "ug, true",
        "az-AZ, false",
    })
    void detectsDirection(final String tag, final boolean rightToLeft) {
        assertEquals(rightToLeft, TextDirection.isRightToLeft(Locale.forLanguageTag(tag)), tag);
    }

    @ParameterizedTest
    @CsvSource({
        // letters of one direction decide
        "سنڌي, sd-IN, true",
        "ਪੰਜਾਬੀ, pa-PK, false",
        "EEEE d MMMM y, ar-EG, false",
        "العربية, de-DE, true",
        // otherwise the script the JDK uses for the locale
        "-5, sd-IN, true",
        "-5, pa-PK, false",
        "-5, uz-AF, false",
        "-5, kk-CN, false",
        "-5, ar-EG, true",
        "-5, he-IL, true",
        "-5, de-DE, false",
        "'‏5 USD ريال', ar-EG, true",
        "'', fa-IR, true",
        ", en-US, false",
    })
    void textsFollowTheirScript(final String text, final String tag, final boolean rightToLeft) {
        assertEquals(rightToLeft, TextDirection.isRightToLeft(text, Locale.forLanguageTag(tag)), tag);
    }
}
