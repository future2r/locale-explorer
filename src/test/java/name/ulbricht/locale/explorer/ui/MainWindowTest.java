package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.TestView.withMainWindow;
import static name.ulbricht.locale.explorer.ui.UserInput.enter;
import static name.ulbricht.locale.explorer.ui.UserInput.focusCell;
import static name.ulbricht.locale.explorer.ui.UserInput.selectTabOf;
import static name.ulbricht.locale.explorer.ui.UserInput.showStage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.Category;

/// Uses the toolbar and the code panel of the main window like a user, without opening a window.
class MainWindowTest {

    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");

    // --- Date and time -------------------------------------------------------------------

    @Test
    void toolbarSetsDateAndTime() throws Exception {
        withMainWindow(Category.SYSTEM, window -> {
            final var state = window.state();
            window.node("datePicker", DatePicker.class).setValue(LocalDate.of(2027, 1, 2));
            assertEquals(LocalDateTime.of(2027, 1, 2, 14, 35, 7), state.getDateTime());

            final var timeField = window.node("timeField", TextField.class);
            enterTime(timeField, "08:15");
            assertEquals(LocalDateTime.of(2027, 1, 2, 8, 15), state.getDateTime());
            assertEquals("08:15:00", timeField.getText());
            enterTime(timeField, "25:00");
            assertEquals(LocalDateTime.of(2027, 1, 2, 8, 15), state.getDateTime());
            assertEquals("25:00", timeField.getText());
        });
    }

    @Test
    void timeFieldShowsTheTimeInUseAfterLiveMode() throws Exception {
        withMainWindow(Category.SYSTEM, window -> {
            final var state = window.state();
            showStage(window.root().getScene());
            final var timeField = window.node("timeField", TextField.class);
            timeField.requestFocus();
            // like a tick of the clock: the focused field is left alone
            state.setNow(Instant.parse("2026-11-24T10:00:45Z"));
            assertEquals("14:35:07", timeField.getText());
            window.root().lookup("#liveCheck").requestFocus();
            assertEquals("11:00:45", timeField.getText());
            assertEquals(LocalTime.of(11, 0, 45), state.getDateTime().toLocalTime());

            // an edited time is taken over
            timeField.requestFocus();
            timeField.setText("12:00");
            window.root().lookup("#liveCheck").requestFocus();
            assertEquals(LocalTime.of(12, 0), state.getDateTime().toLocalTime());
        });
    }

    @ParameterizedTest
    @EnumSource(value = Category.class, names = {"DATE_TIME", "CALENDAR", "TIME_ZONES"})
    void unusableDatesAreReplacedByTheDateInUse(final Category category) throws Exception {
        withMainWindow(category, window -> {
            final var state = window.state();
            final var date = state.getDateTime().toLocalDate();
            final var datePicker = window.node("datePicker", DatePicker.class);
            for (final var text : List.of("", "+300000000-01-01", "-999999999-01-01", "+999999999-12-31")) {
                datePicker.getEditor().setText(text);
                datePicker.commitValue();
                assertEquals(date, state.getDateTime().toLocalDate());
                assertEquals(date, datePicker.getValue());
                assertEquals(date.toString(), datePicker.getEditor().getText());
            }
            for (final var year : List.of(AppState.MAX_YEAR, -AppState.MAX_YEAR)) {
                datePicker.setValue(LocalDate.of(year, 1, 1));
                assertEquals(year, state.getDateTime().getYear());
            }
        });
    }

    // --- Locales and zone ----------------------------------------------------------------

    @Test
    void toolbarSetsTheMainLocale() throws Exception {
        withMainWindow(Category.SYSTEM, window -> {
            final var state = window.state();
            final ComboBox<Locale> box = window.box("mainLocaleBox");
            enter(box, "ja-JP-u-ca-japanese");
            assertEquals("ja-JP-u-ca-japanese", state.getMainLocale().toLanguageTag());
            enter(box, "!");
            assertEquals("ja-JP-u-ca-japanese", state.getMainLocale().toLanguageTag());
            assertEquals(state.getMainLocale(), box.getValue());
        });
    }

    @Test
    void toolbarAddsAndRemovesCompareLocales() throws Exception {
        withMainWindow(Category.SYSTEM, window -> {
            window.<Locale>box("addCompareBox").setValue(Locale.forLanguageTag("th-TH"));
            assertEquals(List.of("en-US", "ar-EG", "th-TH"), compareTags(window));
            final var chips = window.node("compareChips", HBox.class);
            ((Button) chips.getChildren().getFirst()).fire();
            assertEquals(List.of("ar-EG", "th-TH"), compareTags(window));
            assertEquals(2, chips.getChildren().size());
        });
    }

    @Test
    void toolbarSetsTheZone() throws Exception {
        withMainWindow(Category.SYSTEM, window -> {
            final var state = window.state();
            final ComboBox<String> box = window.box("zoneBox");
            enter(box, " Asia/Tokyo ");
            assertEquals("Asia/Tokyo", state.getZone().getId());
            enter(box, "Mars/Olympus");
            assertEquals("Asia/Tokyo", state.getZone().getId());
            assertTrue(box.getPseudoClassStates().contains(ERROR));
            enter(box, "+05:30");
            assertEquals("+05:30", state.getZone().getId());
            assertFalse(box.getPseudoClassStates().contains(ERROR));
        });
    }

    // --- Code panel ----------------------------------------------------------------------

    @ParameterizedTest
    @CsvSource({"LOCALE, allTable", "SYSTEM, experimentTable", "DATE_TIME, namesTable"})
    void codeOfTheSelectedRowIsShownAgainWhenTheTableGetsTheFocus(final Category category, final String tableId)
            throws Exception {
        withMainWindow(category, window -> {
            showStage(window.root().getScene());
            final var hint = window.code();
            final var host = window.root().lookup(".category-host");
            final var tabs = (TabPane) host.lookup(".category-tabs");
            selectTabOf(tabs, tableId);
            final var table = Views.table(host, tableId);
            focusCell(table, 3, 1);
            table.getSelectionModel().select(3);
            table.requestFocus();
            final var code = window.code();
            assertNotEquals(hint, code);

            final var tab = tabs.getSelectionModel().getSelectedIndex();
            tabs.requestFocus();
            tabs.getSelectionModel().select(tab == 0 ? 1 : 0);
            assertEquals(hint, window.code());
            tabs.getSelectionModel().select(tab);
            table.requestFocus();
            assertEquals(code, window.code());
        });
    }

    private static void enterTime(final TextField field, final String text) {
        field.setText(text);
        field.getOnAction().handle(null);
    }

    private static List<String> compareTags(final TestView window) {
        return window.state().getCompareLocales().stream().map(Locale::toLanguageTag).toList();
    }
}
