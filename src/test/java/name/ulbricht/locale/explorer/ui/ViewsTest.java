package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Views.cells;
import static name.ulbricht.locale.explorer.ui.Views.descendants;
import static name.ulbricht.locale.explorer.ui.Views.load;
import static name.ulbricht.locale.explorer.ui.Views.loadMain;
import static name.ulbricht.locale.explorer.ui.Views.sort;
import static name.ulbricht.locale.explorer.ui.Views.state;
import static name.ulbricht.locale.explorer.ui.Views.table;
import static name.ulbricht.locale.explorer.ui.Views.tables;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.Collator;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumnBase;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.Category;

/// Loads the views from their FXML files, without opening a window.
class ViewsTest {

    @ParameterizedTest
    @EnumSource(Category.class)
    void categoryViewsLoadAndFollowTheState(final Category category) throws Exception {
        FxThread.run(() -> {
            for (final var language : List.of(UiLanguage.GERMAN, UiLanguage.ARABIC)) {
                final var state = state(language, category);
                final var view = load(state);
                final var tables = tables(view.node());
                assertFalse(tables.isEmpty());
                for (final var table : tables) {
                    assertFalse(table.getItems().isEmpty(), table.getId());
                }

                state.setMainLocale(Locale.forLanguageTag("th-TH"));
                state.getCompareLocales().setAll(Locale.JAPAN);
                state.setZone(ZoneId.of("Asia/Kolkata"));
                state.setDateTime(LocalDateTime.of(1, 1, 1, 0, 0));
                // tables with a column per locale; the system view has none
                final var headers = tables.stream().map(table -> table.getColumns().stream()
                        .map(TableColumnBase::getText).toList()).toList();
                assertEquals(category != Category.SYSTEM,
                        headers.stream().anyMatch(texts -> texts.containsAll(List.of("th-TH", "ja-JP"))));
                view.controller().dispose();
            }
        });
    }

    @ParameterizedTest
    @EnumSource(Category.class)
    void everyInputHasANameForScreenReaders(final Category category) throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, category));
            assertInputsAreNamed(view.node());
            view.controller().dispose();
        });
    }

    @ParameterizedTest
    @EnumSource(Category.class)
    void mainWindowShowsTheCategory(final Category category) throws Exception {
        FxThread.run(() -> {
            final var loader = loadMain(state(UiLanguage.ENGLISH, category));
            final Parent root = loader.getRoot();
            assertFalse(tables(root.lookup(".category-host")).isEmpty());

            final var settings = (MenuButton) root.lookup(".settings-button");
            assertInputsAreNamed(((CustomMenuItem) settings.getItems().getFirst()).getContent());
            ((MainController) loader.getController()).dispose();
        });
    }

    @ParameterizedTest
    @EnumSource(Category.class)
    void resolutionHintNamesTheOffsetOfAnOverlap(final Category category) throws Exception {
        TestView.withMainWindow(category, window -> {
            final var state = window.state();
            final var hint = (Label) window.root().lookup(".resolution-hint");
            assertFalse(hint.isVisible());
            state.setDateTime(LocalDateTime.of(2027, 10, 31, 2, 30));
            assertTrue(hint.getText().contains("earlier offset +02:00"), hint.getText());
            state.setNow(Instant.parse("2027-10-31T01:30:01Z"));
            assertTrue(hint.getText().contains("later offset +01:00"), hint.getText());
        });
    }

    @Test
    void offsetsAreSortedByTheirLength() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.GERMAN, Category.TIME_ZONES);
            final var view = load(state);
            final var table = table(view.node(), "allTable");
            sort(table, "allOffsetColumn");
            assertSortedOffsets(table);

            // other offsets in summer
            table.getSelectionModel().select(100);
            final Object selected = table.getSelectionModel().getSelectedItem();
            state.setDateTime(LocalDateTime.of(2026, 7, 1, 12, 0));
            assertSortedOffsets(table);
            assertEquals(selected, table.getSelectionModel().getSelectedItem());
            view.controller().dispose();
        });
    }

    @Test
    void namesAreSortedByTheRulesOfTheUiLanguage() throws Exception {
        final var defaultLocale = Locale.getDefault();
        // table columns sort by the default locale unless told otherwise; Swedish sorts Ä after Z
        Locale.setDefault(Locale.forLanguageTag("sv-SE"));
        try {
            FxThread.run(() -> {
                for (final var category : List.of(Category.LOCALE, Category.CURRENCY, Category.TIME_ZONES)) {
                    final var view = load(state(UiLanguage.GERMAN, category));
                    final var table = table(view.node(), "allTable");
                    final var column = category == Category.LOCALE ? "allNameUiColumn" : "allNameColumn";
                    sort(table, column);
                    final var names = cells(table, column).stream().map(Object::toString).toList();
                    assertEquals(names.stream().sorted(Collator.getInstance(Locale.GERMAN)).toList(), names);
                    view.controller().dispose();
                }
            });
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }

    private static void assertSortedOffsets(final TableView<?> table) {
        final var seconds = cells(table, "allOffsetColumn").stream()
                .map(offset -> ((ZoneOffset) offset).getTotalSeconds()).toList();
        assertTrue(seconds.getFirst() < 0 && seconds.getLast() > 0, seconds.toString());
        assertEquals(seconds.stream().sorted().toList(), seconds);
    }

    private static void assertInputsAreNamed(final Node root) {
        final var nodes = descendants(root);
        final var labeled = nodes.stream().filter(Label.class::isInstance)
                .map(label -> ((Label) label).getLabelFor()).toList();
        final var inputs = nodes.stream().filter(node -> node instanceof TextInputControl
                || node instanceof ComboBoxBase<?> || node instanceof Spinner<?>).toList();
        for (final var input : inputs) {
            assertTrue(labeled.contains(input)
                    || input.getAccessibleText() != null && !input.getAccessibleText().isBlank(), input.toString());
        }
    }
}
