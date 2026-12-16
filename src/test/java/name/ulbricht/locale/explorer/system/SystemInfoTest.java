package name.ulbricht.locale.explorer.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import java.util.TimeZone;

import org.junit.jupiter.api.Test;


class SystemInfoTest {

    @Test
    void runtimeAndDefaults() {
        final var runtime = SystemInfo.runtimeFacts();
        assertEquals(Runtime.version().toString(), runtime.getFirst().value());
        assertTrue(runtime.stream().anyMatch(fact -> "system.notAvailable".equals(fact.valueKey())));
        assertFalse(SystemInfo.defaultFacts().isEmpty());
    }

    @Test
    void availability() {
        final var facts = SystemInfo.availabilityFacts(Locale.forLanguageTag("de-DE"));
        assertTrue(facts.getFirst().value().endsWith("de-DE ✓"), facts.getFirst().value());
        final var withExtension = SystemInfo.availabilityFacts(Locale.forLanguageTag("de-DE-u-nu-arab"))
                .getFirst().value();
        assertTrue(withExtension.endsWith(" ✓"), withExtension);
        final var legacyThai = SystemInfo.availabilityFacts(Locale.forLanguageTag("th-TH-u-nu-thai-x-lvariant-TH"))
                .getFirst().value();
        assertTrue(legacyThai.endsWith(" ✓"), legacyThai);
    }

    @Test
    void experimentsFollowTheDefaultsExceptTheControls() {
        final var before = SystemInfo.Defaults.current();
        final var turkish = new SystemInfo.Defaults(Locale.forLanguageTag("tr-TR"), Locale.forLanguageTag("tr-TR"),
                Locale.forLanguageTag("tr-TR"), TimeZone.getTimeZone("Asia/Tokyo"));
        final var english = new SystemInfo.Defaults(Locale.US, Locale.US, Locale.US, TimeZone.getTimeZone("UTC"));
        final var upper = SystemInfo.EXPERIMENTS.getFirst();
        final var control = SystemInfo.EXPERIMENTS.get(3);
        try {
            turkish.apply();
            assertEquals(turkish, SystemInfo.Defaults.current());
            assertEquals("TİTLE", upper.evaluate());
            assertEquals("1234.5", control.evaluate());
            english.apply();
            assertEquals("TITLE", upper.evaluate());
            assertEquals("1234.5", control.evaluate());
        } finally {
            before.apply();
        }
    }

    @Test
    void originalValuesDoNotFollowChangedDefaults() {
        final var upper = SystemInfo.EXPERIMENTS.getFirst();
        final var before = SystemInfo.originalValue(upper);
        final var defaults = SystemInfo.Defaults.current();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals(before, SystemInfo.originalValue(upper));
        } finally {
            defaults.apply();
        }
        assertThrows(IllegalArgumentException.class,
                () -> SystemInfo.originalValue(new SystemInfo.Experiment("x", "x;", () -> "x")));
    }
}
