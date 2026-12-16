package name.ulbricht.locale.explorer.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.time.LocalTimeResolution;

/// The state of the application, shared by all views.
///
/// Views are rebuilt when the UI language changes, so everything that must survive that lives
/// here rather than in the controllers.
public final class AppState {

    /// Smallest selectable font size in pixels.
    public static final int MIN_FONT_SIZE = 10;
    /// Largest selectable font size in pixels.
    public static final int MAX_FONT_SIZE = 24;
    /// Largest supported year, also before the common era. Beyond about 292 million years, the
    /// instant does not fit into a `java.util.Date`.
    public static final int MAX_YEAR = 100_000_000;

    private final ObjectProperty<UiLanguage> uiLanguage = new SimpleObjectProperty<>(this, "uiLanguage");
    private final ObjectProperty<Theme> theme = new SimpleObjectProperty<>(this, "theme");
    private final IntegerProperty fontSize = new SimpleIntegerProperty(this, "fontSize");
    private final ObjectProperty<Locale> mainLocale = new SimpleObjectProperty<>(this, "mainLocale");
    private final ObservableList<Locale> compareLocales = FXCollections.observableArrayList();
    private final ObjectProperty<ZoneId> zone = new SimpleObjectProperty<>(this, "zone");
    private final ObjectProperty<LocalDateTime> dateTime = new SimpleObjectProperty<>(this, "dateTime");
    private final BooleanProperty live = new SimpleBooleanProperty(this, "live");
    private Category category;
    /// The offset of a date-time set with [#setNow]; `null` for one chosen by the user.
    private ZoneOffset offset;

    /// Creates the state with the given initial values.
    ///
    /// @param settings the initial values
    public AppState(final Settings settings) {
        this.uiLanguage.set(settings.uiLanguage());
        this.theme.set(settings.theme());
        this.fontSize.set(Math.clamp(settings.fontSize(), MIN_FONT_SIZE, MAX_FONT_SIZE));
        this.mainLocale.set(settings.mainLocale());
        this.compareLocales.setAll(settings.compareLocales());
        this.zone.set(settings.zone());
        this.dateTime.set(settings.dateTime());
        this.category = settings.category();
    }

    /// Captures the current values.
    ///
    /// @return the settings
    public Settings toSettings() {
        return new Settings(getUiLanguage(), getTheme(), getFontSize(), getMainLocale(),
                List.copyOf(this.compareLocales), getZone(), getDateTime(), getCategory());
    }

    /// Returns the main locale followed by the compare locales, without duplicates.
    ///
    /// These are the columns of the result tables.
    ///
    /// @return the locales in column order
    public List<Locale> columnLocales() {
        return Stream.concat(Stream.of(getMainLocale()), this.compareLocales.stream()).distinct().toList();
    }

    /// Resolves the local date-time in the selected zone.
    ///
    /// If it occurs twice, the current time keeps its own offset; a date-time chosen by the user
    /// gets the earlier offset.
    ///
    /// @return the resolution, including gap and overlap information
    public LocalTimeResolution resolution() {
        return LocalTimeResolution.of(getDateTime(), getZone(), this.offset);
    }

    /// Returns the property holding the language of the user interface.
    ///
    /// @return the property
    public ObjectProperty<UiLanguage> uiLanguageProperty() {
        return this.uiLanguage;
    }

    public UiLanguage getUiLanguage() {
        return this.uiLanguage.get();
    }

    /// Sets the language of the user interface.
    ///
    /// @param value the new value
    public void setUiLanguage(final UiLanguage value) {
        this.uiLanguage.set(value);
    }

    /// Returns the property holding the color theme.
    ///
    /// @return the property
    public ObjectProperty<Theme> themeProperty() {
        return this.theme;
    }

    public Theme getTheme() {
        return this.theme.get();
    }

    /// Sets the color theme.
    ///
    /// @param value the new value
    public void setTheme(final Theme value) {
        this.theme.set(value);
    }

    /// Returns the property holding the font size in pixels.
    ///
    /// @return the property
    public IntegerProperty fontSizeProperty() {
        return this.fontSize;
    }

    public int getFontSize() {
        return this.fontSize.get();
    }

    /// Sets the font size in pixels.
    ///
    /// The value is clamped to [#MIN_FONT_SIZE] .. [#MAX_FONT_SIZE].
    ///
    /// @param value the new value
    public void setFontSize(final int value) {
        this.fontSize.set(Math.clamp(value, MIN_FONT_SIZE, MAX_FONT_SIZE));
    }

    /// Returns the property holding the locale being examined.
    ///
    /// @return the property
    public ObjectProperty<Locale> mainLocaleProperty() {
        return this.mainLocale;
    }

    public Locale getMainLocale() {
        return this.mainLocale.get();
    }

    /// Sets the locale being examined.
    ///
    /// @param value the new value
    public void setMainLocale(final Locale value) {
        this.mainLocale.set(value);
    }

    /// Returns the further locales to compare the main locale with.
    ///
    /// @return the modifiable, observable list
    public ObservableList<Locale> getCompareLocales() {
        return this.compareLocales;
    }

    /// Adds a locale to compare the main locale with, unless it is already shown.
    ///
    /// @param locale the locale
    public void addCompareLocale(final Locale locale) {
        if (!locale.equals(getMainLocale()) && !this.compareLocales.contains(locale)) {
            this.compareLocales.add(locale);
        }
    }

    /// Returns the property holding the selected time zone.
    ///
    /// @return the property
    public ObjectProperty<ZoneId> zoneProperty() {
        return this.zone;
    }

    public ZoneId getZone() {
        return this.zone.get();
    }

    /// Sets the selected time zone.
    ///
    /// @param value the new value
    public void setZone(final ZoneId value) {
        this.zone.set(value);
    }

    /// Returns the property holding the sample local date-time.
    ///
    /// @return the property
    public ObjectProperty<LocalDateTime> dateTimeProperty() {
        return this.dateTime;
    }

    public LocalDateTime getDateTime() {
        return this.dateTime.get();
    }

    /// Returns whether a date can be used as sample date.
    ///
    /// @param date the date
    /// @return whether all formats support its year
    public static boolean isSupported(final LocalDate date) {
        return Math.abs(date.getYear()) <= MAX_YEAR;
    }

    /// Sets the sample local date-time.
    ///
    /// @param value the new value
    public void setDateTime(final LocalDateTime value) {
        if (!value.equals(getDateTime())) {
            this.offset = null;
            this.dateTime.set(value);
        }
    }

    /// Sets the sample date-time to the current time in the selected zone, in whole seconds.
    ///
    /// @param now the current time
    public void setNow(final Instant now) {
        final var zoned = now.atZone(getZone()).truncatedTo(ChronoUnit.SECONDS);
        this.offset = zoned.getOffset();
        this.dateTime.set(zoned.toLocalDateTime());
    }

    /// Returns the property holding whether the sample date-time keeps following the clock.
    ///
    /// @return the property
    public BooleanProperty liveProperty() {
        return this.live;
    }

    public boolean isLive() {
        return this.live.get();
    }

    /// Sets whether the sample date-time keeps following the clock.
    ///
    /// @param value the new value
    public void setLive(final boolean value) {
        this.live.set(value);
    }

    /// Returns the selected category.
    ///
    /// @return the category
    public Category getCategory() {
        return this.category;
    }

    /// Sets the selected category.
    ///
    /// @param value the new value
    public void setCategory(final Category value) {
        this.category = value;
    }
}
