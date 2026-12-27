package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.TestView.withCategory;
import static name.ulbricht.locale.explorer.ui.UserInput.enter;
import static name.ulbricht.locale.explorer.ui.UserInput.selectCell;
import static name.ulbricht.locale.explorer.ui.Views.state;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.Collator;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import javafx.css.PseudoClass;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import org.junit.jupiter.api.Test;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.locale.LocaleExtensions;
import name.ulbricht.locale.explorer.model.Category;

/// Uses the inputs of the categories like a user, without opening a window.
class CategoryInputTest {

    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");

    // --- Locale --------------------------------------------------------------------------

    @Test
    void filtersOfTheLocaleListCombine() throws Exception {
        withCategory(state(UiLanguage.GERMAN, Category.LOCALE), view -> {
            final var table = view.table("allTable");
            final var all = table.getItems().size();
            final var filter = view.node("filterField", TextField.class);
            filter.setText(" ÄGYPT ");
            assertEquals(List.of("ar-Arab-EG", "ar-EG"), Views.cells(table, "allTagColumn"));
            filter.setText("日本語");
            assertEquals(List.of("ja", "ja-JP"), Views.cells(table, "allTagColumn").stream().limit(2).toList());
            view.node("withRegionCheck", CheckBox.class).setSelected(true);
            assertFalse(Views.cells(table, "allTagColumn").contains("ja"));
            filter.setText("");
            view.node("rtlOnlyCheck", CheckBox.class).setSelected(true);
            final var tags = Views.cells(table, "allTagColumn");
            assertTrue(tags.contains("ar-EG") && tags.contains("he-IL") && !tags.contains("ar"), tags.toString());
            assertFalse(tags.contains("de-DE"), tags.toString());
            final var count = view.label("countLabel").getText();
            assertTrue(count.contains(String.valueOf(tags.size())) && tags.size() < all, count);
        });
    }

    @Test
    void extensionsAreAddedToTheMainLocale() throws Exception {
        withCategory(Category.LOCALE, view -> {
            final var state = view.state();
            final var boxes = Views.descendants(view.node("extGrid", GridPane.class)).stream()
                    .filter(ComboBox.class::isInstance).map(ComboBox.class::cast).toList();
            final var numberBox = boxes.get(LocaleExtensions.KEYS.indexOf("nu"));
            final var result = view.label("extResultLabel");
            final var error = view.label("extErrorLabel");
            enter(numberBox, "thai");
            assertEquals("de-DE-u-nu-thai", result.getText());
            enter(numberBox, "!");
            assertEquals("", result.getText());
            assertTrue(error.isVisible());
            enter(numberBox, "arab");
            assertFalse(error.isVisible());
            view.press("Add to comparison");
            assertEquals("de-DE-u-nu-arab", state.getCompareLocales().getLast().toLanguageTag());
            view.press("Use as main locale");
            assertEquals("de-DE-u-nu-arab", state.getMainLocale().toLanguageTag());
            assertEquals("arab", numberBox.getValue());
        });
    }

    @Test
    void priorityListIsMatched() throws Exception {
        withCategory(Category.LOCALE, view -> {
            final ComboBox<String> box = view.box("priorityBox");
            final var lookup = view.label("lookupLabel");
            final var error = view.label("matchErrorLabel");
            enter(box, "xx, fr-CH;q=0.5");
            assertEquals("fr-CH", lookup.getText());
            assertEquals(List.of("xx", "fr-ch"), Views.cells(view.table("rangesTable"), "rangeColumn"));
            enter(box, "de;q=5");
            assertTrue(error.isVisible());
            assertEquals("", lookup.getText());
        });
    }

    // --- Date and time -------------------------------------------------------------------

    @Test
    void emptySkeletonRemovesTheError() throws Exception {
        withCategory(Category.DATE_TIME, view -> {
            final ComboBox<String> box = view.box("skeletonBox");
            final var error = view.label("skeletonError");
            enter(box, "xyz");
            assertTrue(error.isVisible());
            enter(box, "");
            assertFalse(error.isVisible());
        });
    }

    @Test
    void enteredTextsAreRememberedIfTheyAreValid() throws Exception {
        withCategory(Category.DATE_TIME, view -> {
            final ComboBox<String> box = view.box("patternBox");
            enter(box, "uuuu'x'");
            enter(box, "'unfinished");
            assertEquals("uuuu'x'", box.getItems().getFirst());
            assertEquals("'unfinished", box.getValue());
            assertEquals("uuuu'x'", Views.store().loadHistory("datetime.pattern").getFirst());
        });
    }

    // --- Time zones ----------------------------------------------------------------------

    @Test
    void gapSuggestionsFollowTheToolbarAndKeepTheInput() throws Exception {
        final var state = state(UiLanguage.ENGLISH, Category.TIME_ZONES);
        state.setDateTime(LocalDateTime.of(2026, 1, 15, 12, 0));
        withCategory(state, view -> {
            view.selectTabOf("resolutionTable");
            view.show();
            final ComboBox<String> box = view.box("localDateTimeBox");
            assertTrue(box.getItems().containsAll(List.of("2026-03-29T02:30", "2026-01-15T12:00")),
                    box.getItems().toString());
            final var value = box.getValue();
            box.getEditor().setText("2026-05-");
            box.getEditor().positionCaret(4);

            state.setDateTime(LocalDateTime.of(2026, 12, 24, 18, 30));
            assertTrue(box.getItems().containsAll(List.of("2027-03-28T02:30", "2026-12-24T18:30")),
                    box.getItems().toString());
            assertFalse(box.getItems().contains("2026-03-29T02:30"), box.getItems().toString());
            assertEquals(value, box.getValue());
            assertEquals("2026-05-", box.getEditor().getText());
            assertEquals(4, box.getEditor().getCaretPosition());
        });
    }

    @Test
    void filtersOfTheZoneListCombine() throws Exception {
        withCategory(Category.TIME_ZONES, view -> {
            final var table = view.table("allTable");
            view.node("unusualCheck", CheckBox.class).setSelected(true);
            final var unusual = Views.cells(table, "allIdColumn");
            assertTrue(unusual.contains("Asia/Kolkata") && unusual.contains("Australia/Adelaide"), unusual.toString());
            assertFalse(unusual.contains("Europe/Berlin"), unusual.toString());
            view.node("dstCheck", CheckBox.class).setSelected(true);
            final var both = Views.cells(table, "allIdColumn");
            assertTrue(both.contains("Australia/Adelaide") && !both.contains("Asia/Kolkata"), both.toString());
            view.node("filterField", TextField.class).setText("ADELAIDE");
            assertEquals(List.of("Australia/Adelaide"), Views.cells(table, "allIdColumn"));
        });
    }

    @Test
    void worldClockZonesAreAddedRemovedAndStored() throws Exception {
        withCategory(Category.TIME_ZONES, view -> {
            final var table = view.table("worldTable");
            final ComboBox<String> box = view.box("addZoneBox");
            final var before = table.getItems().size();
            for (final var text : List.of("Asia/Tehran", "Asia/Tehran", "Mars/Olympus")) {
                box.setValue(text);
                view.press("Add");
                assertEquals(before + 1, table.getItems().size());
            }
            assertTrue(box.getPseudoClassStates().contains(ERROR));
            assertEquals("Asia/Tehran", Views.store().loadWorldZones(List.of()).getLast().getId());

            view.press("Remove selected");
            assertEquals(before + 1, table.getItems().size(), "nothing selected");
            selectCell(table, before, 0);
            view.press("Remove selected");
            assertEquals(before, table.getItems().size());
            assertEquals(before, Views.store().loadWorldZones(List.of()).size());
        });
    }

    // --- Currency and system -------------------------------------------------------------

    @Test
    void currencySymbolsStaySortedForAnotherLocale() throws Exception {
        withCategory(Category.CURRENCY, view -> {
            final var state = view.state();
            final var table = view.table("allTable");
            Views.sort(table, "allSymbolColumn");
            for (final var locale : List.of(Locale.JAPAN, Locale.forLanguageTag("ar-EG"))) {
                state.setMainLocale(locale);
                final var symbols = Views.cells(table, "allSymbolColumn").stream().map(Object::toString).toList();
                assertEquals(symbols.stream().sorted(Collator.getInstance()).toList(), symbols);
            }
        });
    }

    @Test
    void jvmDefaultsAreAppliedAndReset() throws Exception {
        final var displayLocale = Locale.getDefault(Locale.Category.DISPLAY);
        final var formatLocale = Locale.getDefault(Locale.Category.FORMAT);
        final var zone = TimeZone.getDefault();
        withCategory(Category.SYSTEM, view -> {
            final ComboBox<Locale> localeBox = view.box("defaultLocaleBox");
            final ComboBox<Object> scopeBox = view.box("scopeBox");
            final ComboBox<String> zoneBox = view.box("defaultZoneBox");
            localeBox.setValue(Locale.forLanguageTag("ar-EG"));
            scopeBox.setValue(scopeBox.getItems().stream().filter(scope -> "FORMAT".equals(scope.toString()))
                    .findFirst().orElseThrow());
            zoneBox.setValue("Asia/Tokyo");
            view.press(Messages.bundle(UiLanguage.ENGLISH).getString("system.change.apply"));
            assertEquals(Locale.forLanguageTag("ar-EG"), Locale.getDefault(Locale.Category.FORMAT));
            assertEquals(displayLocale, Locale.getDefault(Locale.Category.DISPLAY));
            assertEquals("Asia/Tokyo", TimeZone.getDefault().getID());

            zoneBox.setValue("Mars/Olympus");
            view.press(Messages.bundle(UiLanguage.ENGLISH).getString("system.change.apply"));
            assertEquals("Asia/Tokyo", TimeZone.getDefault().getID());

            view.press(Messages.bundle(UiLanguage.ENGLISH).getString("system.change.reset"));
            assertEquals(formatLocale, Locale.getDefault(Locale.Category.FORMAT));
            assertEquals(zone, TimeZone.getDefault());
            assertEquals(zone.getID(), zoneBox.getValue());
        });
    }
}
