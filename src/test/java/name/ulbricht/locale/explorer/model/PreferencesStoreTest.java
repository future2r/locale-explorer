package name.ulbricht.locale.explorer.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import name.ulbricht.locale.explorer.i18n.UiLanguage;

class PreferencesStoreTest {

    private Preferences node;
    private PreferencesStore store;

    @BeforeEach
    void createNode() {
        this.node = Preferences.userRoot().node("name/ulbricht/locale-explorer-test");
        this.store = new PreferencesStore(this.node);
    }

    @AfterEach
    void removeNode() throws BackingStoreException {
        this.node.removeNode();
        this.node.flush();
    }

    @Test
    void testsUseInMemoryPreferences() {
        assertInstanceOf(InMemoryPreferences.class, Preferences.userRoot());
    }

    @Test
    void settingsRoundTrip() {
        final var settings = new Settings(UiLanguage.FRENCH, Theme.DARK, 17, Locale.forLanguageTag("ar-EG-u-nu-latn"),
                List.of(Locale.JAPAN, Locale.US), ZoneId.of("Asia/Kathmandu"),
                LocalDateTime.of(2026, 11, 24, 14, 35), Category.SORTING);
        this.store.save(settings);

        final var loaded = this.store.load();
        // the date-time is not stored
        assertEquals(settings, new Settings(loaded.uiLanguage(), loaded.theme(), loaded.fontSize(),
                loaded.mainLocale(), loaded.compareLocales(), loaded.zone(), settings.dateTime(), loaded.category()));
    }

    @Test
    void invalidSettingsFallBackToDefaults() {
        this.node.put("uiLanguage", "xx");
        this.node.put("theme", "PINK");
        this.node.put("fontSize", "large");
        this.node.put("mainLocale", "!");
        this.node.put("zone", "Mars/Olympus");
        this.node.put("category", "nothing");

        final var settings = this.store.load();
        assertEquals(Theme.SYSTEM, settings.theme());
        assertEquals(13, settings.fontSize());
        assertEquals(Locale.getDefault(Locale.Category.FORMAT), settings.mainLocale());
        assertEquals(List.of(Locale.US), settings.compareLocales());
        assertEquals(ZoneId.systemDefault(), settings.zone());
        assertEquals(Category.LOCALE, settings.category());
    }

    @Test
    void worldZonesUseDefaultsUntilSaved() {
        final var defaults = List.of(ZoneId.of("Europe/Berlin"));
        assertEquals(defaults, this.store.loadWorldZones(defaults));

        final var zones = List.of(ZoneId.of("Asia/Kathmandu"), ZoneId.of("UTC"));
        this.store.saveWorldZones(zones);
        assertEquals(zones, this.store.loadWorldZones(defaults));

        this.store.saveWorldZones(List.of());
        assertEquals(List.of(), this.store.loadWorldZones(defaults));
    }

    @Test
    void unknownZonesAreSkipped() {
        this.node.put("worldZones", "Europe/Berlin,Mars/Olympus,UTC");
        assertEquals(List.of(ZoneId.of("Europe/Berlin"), ZoneId.of("UTC")), this.store.loadWorldZones(List.of()));
    }

    @Test
    void historyKeepsTheMostRecentEntriesFirst() {
        this.store.addHistory("field", "a");
        this.store.addHistory("field", "b");
        assertEquals(List.of("b", "a"), this.store.loadHistory("field"));
        assertEquals(List.of("a", "b"), this.store.addHistory("field", "a"));
        assertEquals(List.of("a", "b"), this.store.loadHistory("field"));
    }

    @Test
    void historyStaysWithinTheValueLimitOfThePreferences() {
        // an old history from before entries were limited
        this.node.put("history.field", "x".repeat(8000));
        final var history = this.store.addHistory("field", "y".repeat(PreferencesStore.MAX_HISTORY_ENTRY_LENGTH));
        assertEquals(List.of("y".repeat(PreferencesStore.MAX_HISTORY_ENTRY_LENGTH)), history);
        assertTrue(this.node.get("history.field", "").length() <= Preferences.MAX_VALUE_LENGTH);
    }

    @Test
    void historySkipsEntriesThatCannotBeStored() {
        this.store.addHistory("field", "a");
        final var tooLong = "9".repeat(PreferencesStore.MAX_HISTORY_ENTRY_LENGTH + 1);
        assertEquals(List.of("a"), this.store.addHistory("field", tooLong));
        assertEquals(List.of("a"), this.store.addHistory("field", "x\u001Fy"));

        final var longest = "9".repeat(PreferencesStore.MAX_HISTORY_ENTRY_LENGTH);
        for (var i = 0; i < PreferencesStore.MAX_HISTORY; i++) {
            this.store.addHistory("field", i + longest.substring(1));
        }
        assertEquals(PreferencesStore.MAX_HISTORY, this.store.loadHistory("field").size());
    }
}
