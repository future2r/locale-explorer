package name.ulbricht.locale.explorer.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import name.ulbricht.locale.explorer.i18n.UiLanguage;

class AppStateTest {

    private static final LocalDateTime DATE_TIME = LocalDateTime.of(2026, 11, 24, 14, 35, 7);
    private static final LocalDateTime OVERLAP = LocalDateTime.of(2027, 10, 31, 2, 30);

    private final AppState state = new AppState(settings(13));

    @Test
    void keepsTheSettings() {
        assertEquals(settings(13), this.state.toSettings());
        assertFalse(this.state.isLive());
    }

    @Test
    void fontSizeIsClamped() {
        assertEquals(AppState.MAX_FONT_SIZE, new AppState(settings(500)).getFontSize());
        this.state.setFontSize(1);
        assertEquals(AppState.MIN_FONT_SIZE, this.state.getFontSize());
    }

    @Test
    void columnLocalesStartWithTheMainLocaleAndHaveNoDuplicates() {
        this.state.getCompareLocales().setAll(Locale.US, Locale.GERMANY, Locale.JAPAN);
        assertEquals(List.of(Locale.GERMANY, Locale.US, Locale.JAPAN), this.state.columnLocales());
    }

    @Test
    void compareLocalesAreAddedOnce() {
        this.state.getCompareLocales().setAll(Locale.US);
        this.state.addCompareLocale(Locale.US);
        this.state.addCompareLocale(this.state.getMainLocale());
        this.state.addCompareLocale(Locale.JAPAN);
        assertEquals(List.of(Locale.US, Locale.JAPAN), this.state.getCompareLocales());
    }

    @Test
    void currentTimeKeepsItsInstantInAnOverlap() {
        for (final var now : List.of(Instant.parse("2027-10-31T00:30:00Z"), Instant.parse("2027-10-31T01:30:00Z"))) {
            this.state.setNow(now.plusMillis(250));
            assertEquals(OVERLAP, this.state.getDateTime());
            assertEquals(now, this.state.resolution().resolved().toInstant());
        }
        assertTrue(this.state.resolution().isLaterOffset());
    }

    @Test
    void chosenDateTimeUsesTheEarlierOffset() {
        this.state.setNow(Instant.parse("2027-10-31T01:15:00Z"));
        this.state.setDateTime(OVERLAP);
        assertEquals(ZoneOffset.ofHours(2), this.state.resolution().offset());
        assertFalse(this.state.resolution().isLaterOffset());
    }

    @Test
    void confirmingTheShownTimeDoesNotMoveTheInstant() {
        final var now = Instant.parse("2027-10-31T01:30:00Z");
        this.state.setNow(now);
        this.state.setDateTime(this.state.getDateTime());
        assertEquals(now, this.state.resolution().resolved().toInstant());
    }

    private static Settings settings(final int fontSize) {
        return new Settings(UiLanguage.GERMAN, Theme.DARK, fontSize, Locale.GERMANY, List.of(Locale.US),
                ZoneId.of("Europe/Berlin"), DATE_TIME, Category.NUMBERS);
    }
}
