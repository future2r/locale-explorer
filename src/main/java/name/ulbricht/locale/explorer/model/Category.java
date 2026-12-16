package name.ulbricht.locale.explorer.model;

/// The categories in the navigation list on the left.
public enum Category {

    /// Details, extensions and matching of locales.
    LOCALE("locale"),
    /// Localized date and time formats.
    DATE_TIME("dateTime"),
    /// Week rules, month sheets and calendar systems.
    CALENDAR("calendar"),
    /// Names, rules and transitions of time zones.
    TIME_ZONES("timeZones"),
    /// Number formats, symbols and parsing.
    NUMBERS("numbers"),
    /// Currency formats and symbols.
    CURRENCY("currency"),
    /// List and message formats, case mapping and `String.format`.
    LISTS_TEXT("listsText"),
    /// Collation, text boundaries and normalization.
    SORTING("sorting"),
    /// The running JVM and its defaults.
    SYSTEM("system");

    private final String id;

    Category(final String id) {
        this.id = id;
    }

    /// Returns the stable identifier, used for preferences and resource names.
    ///
    /// @return the identifier
    public String id() {
        return this.id;
    }

    /// Returns the key of the translated name.
    ///
    /// @return the message key
    public String messageKey() {
        return "category." + this.id;
    }

    /// Finds a category by its identifier, falling back to [#LOCALE].
    ///
    /// @param id the identifier, may be `null`
    /// @return the category
    public static Category fromId(final String id) {
        for (final var category : values()) {
            if (category.id.equals(id)) {
                return category;
            }
        }
        return LOCALE;
    }
}
