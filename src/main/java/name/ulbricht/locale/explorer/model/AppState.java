package name.ulbricht.locale.explorer.model;

import java.time.LocalDateTime;
import java.time.ZoneId;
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

    private final ObjectProperty<UiLanguage> uiLanguage = new SimpleObjectProperty<>(this, "uiLanguage");
    private final ObjectProperty<Theme> theme = new SimpleObjectProperty<>(this, "theme");
    private final IntegerProperty fontSize = new SimpleIntegerProperty(this, "fontSize");
    private final ObjectProperty<Locale> mainLocale = new SimpleObjectProperty<>(this, "mainLocale");
    private final ObservableList<Locale> compareLocales = FXCollections.observableArrayList();
    private final ObjectProperty<ZoneId> zone = new SimpleObjectProperty<>(this, "zone");
    private final ObjectProperty<LocalDateTime> dateTime = new SimpleObjectProperty<>(this, "dateTime");
    private final BooleanProperty live = new SimpleBooleanProperty(this, "live");
    private final ObjectProperty<Category> category = new SimpleObjectProperty<>(this, "category");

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
        this.category.set(settings.category());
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
    /// @return the resolution, including gap and overlap information
    public LocalTimeResolution resolution() {
        return LocalTimeResolution.of(getDateTime(), getZone());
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

    public ObservableList<Locale> getCompareLocales() {
        return this.compareLocales;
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

    /// Sets the sample local date-time.
    ///
    /// @param value the new value
    public void setDateTime(final LocalDateTime value) {
        this.dateTime.set(value);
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

    /// Returns the property holding the selected category.
    ///
    /// @return the property
    public ObjectProperty<Category> categoryProperty() {
        return this.category;
    }

    public Category getCategory() {
        return this.category.get();
    }

    /// Sets the selected category.
    ///
    /// @param value the new value
    public void setCategory(final Category value) {
        this.category.set(value);
    }
}
