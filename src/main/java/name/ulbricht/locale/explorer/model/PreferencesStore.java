package name.ulbricht.locale.explorer.model;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.text.Locales;

/// Loads and saves [Settings] with [java.util.prefs].
///
/// The date-time is not stored; every start uses the current time.
public final class PreferencesStore {

    private static final String UI_LANGUAGE = "uiLanguage";
    private static final String THEME = "theme";
    private static final String FONT_SIZE = "fontSize";
    private static final String MAIN_LOCALE = "mainLocale";
    private static final String COMPARE_LOCALES = "compareLocales";
    private static final String ZONE = "zone";
    private static final String CATEGORY = "category";

    private static final String WORLD_ZONES = "worldZones";
    private static final String HISTORY_PREFIX = "history.";
    private static final String HISTORY_SEPARATOR = "\u001F";

    /// Maximum number of entries kept per input field.
    public static final int MAX_HISTORY = 10;

    /// Longest entry kept in a history; longer entries are not remembered.
    public static final int MAX_HISTORY_ENTRY_LENGTH = 500;

    private static final int DEFAULT_FONT_SIZE = 13;
    private static final String DEFAULT_COMPARE_LOCALES = "en-US";

    private final Preferences node;

    /// Creates a store on the user preferences node of the application.
    public PreferencesStore() {
        this(Preferences.userRoot().node("name/ulbricht/locale-explorer"));
    }

    /// Creates a store on the given node.
    ///
    /// @param node the preferences node
    public PreferencesStore(final Preferences node) {
        this.node = node;
    }

    /// Loads the settings, using defaults for missing or invalid values.
    ///
    /// @return the settings
    public Settings load() {
        final var uiLanguage = UiLanguage.fromTag(this.node.get(UI_LANGUAGE, null))
                .orElseGet(() -> UiLanguage.fromLocale(Locale.getDefault(Locale.Category.DISPLAY)));
        final var mainLocale = Locales.parseTags(this.node.get(MAIN_LOCALE, null)).stream()
                .findFirst()
                .orElseGet(() -> Locale.getDefault(Locale.Category.FORMAT));
        final var compareLocales = Locales.parseTags(this.node.get(COMPARE_LOCALES, DEFAULT_COMPARE_LOCALES));
        final var zone = parseZone(this.node.get(ZONE, null));
        return new Settings(
                uiLanguage,
                Theme.parse(this.node.get(THEME, null)),
                this.node.getInt(FONT_SIZE, DEFAULT_FONT_SIZE),
                mainLocale,
                compareLocales,
                zone,
                LocalDateTime.now(zone).truncatedTo(ChronoUnit.SECONDS),
                Category.fromId(this.node.get(CATEGORY, null)));
    }

    /// Saves the settings.
    ///
    /// @param settings the settings
    public void save(final Settings settings) {
        this.node.put(UI_LANGUAGE, settings.uiLanguage().tag());
        this.node.put(THEME, settings.theme().name());
        this.node.putInt(FONT_SIZE, settings.fontSize());
        this.node.put(MAIN_LOCALE, settings.mainLocale().toLanguageTag());
        this.node.put(COMPARE_LOCALES, Locales.formatTags(settings.compareLocales()));
        this.node.put(ZONE, settings.zone().getId());
        this.node.put(CATEGORY, settings.category().id());
        flush();
    }

    /// Loads the zones of the world clock.
    ///
    /// Unknown zone IDs are skipped.
    ///
    /// @param defaults the zones to use if none are stored
    /// @return the zones in display order
    public List<ZoneId> loadWorldZones(final List<ZoneId> defaults) {
        final var stored = this.node.get(WORLD_ZONES, null);
        if (stored == null) {
            return defaults;
        }
        final var zones = new ArrayList<ZoneId>();
        for (final var id : stored.split(",")) {
            if (!id.isBlank()) {
                try {
                    zones.add(ZoneId.of(id.strip()));
                } catch (DateTimeException _) {
                    // skip zones that no longer exist
                }
            }
        }
        return List.copyOf(zones);
    }

    /// Saves the zones of the world clock.
    ///
    /// @param zones the zones in display order
    public void saveWorldZones(final List<ZoneId> zones) {
        this.node.put(WORLD_ZONES, String.join(",", zones.stream().map(ZoneId::getId).toList()));
        flush();
    }

    /// Loads the recently used entries of an input field, most recent first.
    ///
    /// @param fieldId the identifier of the field
    /// @return the entries
    public List<String> loadHistory(final String fieldId) {
        final var stored = this.node.get(HISTORY_PREFIX + fieldId, "");
        return stored.isEmpty() ? List.of() : List.of(stored.split(HISTORY_SEPARATOR));
    }

    /// Adds an entry to the history of an input field.
    ///
    /// The entry moves to the front; at most [#MAX_HISTORY] entries are kept. Entries longer than
    /// [#MAX_HISTORY_ENTRY_LENGTH] or containing the internal separator are not remembered, so the
    /// stored value stays within [Preferences#MAX_VALUE_LENGTH].
    ///
    /// @param fieldId the identifier of the field
    /// @param entry   the entry
    /// @return the updated history, most recent first
    public List<String> addHistory(final String fieldId, final String entry) {
        if (entry == null || entry.isBlank() || entry.length() > MAX_HISTORY_ENTRY_LENGTH
                || entry.contains(HISTORY_SEPARATOR)) {
            return loadHistory(fieldId);
        }
        final var history = new ArrayList<String>(loadHistory(fieldId));
        history.remove(entry);
        history.addFirst(entry);
        while (history.size() > MAX_HISTORY
                || String.join(HISTORY_SEPARATOR, history).length() > Preferences.MAX_VALUE_LENGTH) {
            history.removeLast();
        }
        this.node.put(HISTORY_PREFIX + fieldId, String.join(HISTORY_SEPARATOR, history));
        flush();
        return List.copyOf(history);
    }

    private static ZoneId parseZone(final String id) {
        if (id != null) {
            try {
                return ZoneId.of(id);
            } catch (DateTimeException _) {
                // fall through to the system default
            }
        }
        return ZoneId.systemDefault();
    }

    private void flush() {
        try {
            this.node.flush();
        } catch (final BackingStoreException e) {
            System.getLogger(PreferencesStore.class.getName())
                    .log(System.Logger.Level.WARNING, "Could not save preferences", e);
        }
    }
}
