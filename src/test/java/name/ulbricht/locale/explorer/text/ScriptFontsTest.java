package name.ulbricht.locale.explorer.text;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ScriptFontsTest {

    private static final Set<String> INSTALLED = Set.of("Ebrima", "Microsoft Yi Baiti");

    private final ScriptFonts windows = ScriptFonts.forOperatingSystem("Windows 11");

    @Test
    void ethiopicUsesEbrimaOnWindows() {
        final var amharic = Locale.forLanguageTag("am-ET");
        assertEquals(Optional.of("Ebrima"), this.windows.familyFor(amharic.getDisplayName(amharic),
                INSTALLED::contains));
    }

    @Test
    void yiUsesYiBaiti() {
        final var yi = Locale.forLanguageTag("ii-CN");
        assertEquals(Optional.of("Microsoft Yi Baiti"), this.windows.familyFor(yi.getDisplayName(yi),
                INSTALLED::contains));
    }

    @Test
    void coveredScriptsKeepTheDefaultFont() {
        assertEquals(Optional.empty(), this.windows.familyFor("Deutsch (Schweiz) 日本語 العربية", INSTALLED::contains));
        assertEquals(Optional.empty(), this.windows.familyFor(null, INSTALLED::contains));
    }

    @Test
    void missingFontsFallBackToTheNextCandidate() {
        assertEquals(Optional.of("Noto Sans Ethiopic"), this.windows.familyFor("ሰኞ", "Noto Sans Ethiopic"::equals));
        assertEquals(Optional.empty(), this.windows.familyFor("ሰኞ", _ -> false));
    }

    @Test
    void otherSystemsRelyOnTheirOwnFallback() {
        final var linux = ScriptFonts.forOperatingSystem("Linux");
        assertEquals(Optional.empty(), linux.familyFor("ሰኞ", INSTALLED::contains));
    }
}
