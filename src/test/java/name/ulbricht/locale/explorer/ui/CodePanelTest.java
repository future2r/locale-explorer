package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.TestView.withCategory;
import static name.ulbricht.locale.explorer.ui.UserInput.focusCell;
import static name.ulbricht.locale.explorer.ui.UserInput.hide;
import static name.ulbricht.locale.explorer.ui.UserInput.selectCell;
import static name.ulbricht.locale.explorer.ui.UserInput.show;
import static name.ulbricht.locale.explorer.ui.Views.context;
import static name.ulbricht.locale.explorer.ui.Views.state;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;

import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import org.junit.jupiter.api.Test;

import name.ulbricht.locale.explorer.datetime.DateTimeNames;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.Category;
import name.ulbricht.locale.explorer.text.JavaCode;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Checks which code the code panel shows, without opening a window.
class CodePanelTest {

    @Test
    void codePanelIgnoresChangesOfOtherSources() throws Exception {
        FxThread.run(() -> {
            final var area = new TextArea();
            final var panel = new CodePanel(area, "no code");
            assertEquals("no code", area.getText());
            panel.show("first", "a");
            panel.update("second", "b");
            assertEquals("a", area.getText());
            panel.update("first", "c");
            assertEquals("c", area.getText());
            panel.clear();
            panel.update("first", "d");
            assertEquals("no code", area.getText());
        });
    }

    @Test
    void localeTableKeepsTheSelectionAndUpdatesTheCode() throws Exception {
        FxThread.run(() -> {
            final var codeArea = new TextArea();
            final var other = new TextField();
            final var tableView = new TableView<LocaleProperty>();
            final var table = new LocaleTable(tableView, "label",
                    context(state(UiLanguage.ENGLISH, Category.SYSTEM), codeArea));
            table.setLocales(List.of(Locale.GERMANY, Locale.US));
            table.setRows(rows("1", "a", "b"));
            show(new VBox(tableView, codeArea, other));
            tableView.requestFocus();
            selectCell(tableView, 1, 2);
            assertEquals("b1 en-US", codeArea.getText());

            table.setRows(rows("2", "a", "b"));
            final var cell = tableView.getSelectionModel().getSelectedCells().getFirst();
            assertEquals(1, cell.getRow());
            assertEquals(2, cell.getColumn());
            assertEquals("b2 en-US", codeArea.getText());

            other.requestFocus();
            table.setRows(rows("3", "a", "b"));
            assertEquals("b3 en-US", codeArea.getText());
            codeArea.requestFocus();
            table.setRows(rows("4", "a", "b"));
            assertEquals("b3 en-US", codeArea.getText(), "not while the user works with the code");
            other.requestFocus();
            table.setRows(rows("5", "c"));
            assertEquals("no code", codeArea.getText());
            assertTrue(tableView.getSelectionModel().getSelectedCells().isEmpty());
            hide(tableView);
        });
    }

    @Test
    void cellWithAnErrorHasNoCode() throws Exception {
        FxThread.run(() -> {
            final var codeArea = new TextArea();
            final var tableView = new TableView<LocaleProperty>();
            final var table = new LocaleTable(tableView, "label",
                    context(state(UiLanguage.ENGLISH, Category.SYSTEM), codeArea));
            // Locale.Builder does not accept this locale
            table.setLocales(List.of(Locale.GERMANY, Locale.forLanguageTag("de-DE-x-lvariant-ab")));
            table.setRows(List.of(LocaleProperty.literal("row", _ -> "value",
                    locale -> new Locale.Builder().setLocale(locale).build().toLanguageTag())));
            show(new VBox(tableView, codeArea));
            tableView.requestFocus();
            selectCell(tableView, 0, 1);
            assertEquals("de-DE", codeArea.getText());
            selectCell(tableView, 0, 2);
            assertEquals("no code", codeArea.getText());
            hide(tableView);
        });
    }

    @Test
    void codeOfANameFollowsTheLocaleAndTheKind() throws Exception {
        withCategory(Category.DATE_TIME, view -> {
            view.selectTabOf("namesTable");
            view.show();
            final var names = view.table("namesTable");
            // like the first click: the cell gets the focus before the table
            focusCell(names, 2, 1);
            names.requestFocus();
            assertTrue(view.code().contains("GERMANY") || view.code().contains("de-DE"), view.code());

            final ComboBox<Locale> localeBox = view.box("namesLocaleBox");
            localeBox.requestFocus();
            localeBox.setValue(Locale.forLanguageTag("ar-EG"));
            assertTrue(view.code().contains("ar-EG"), view.code());

            final var before = view.code();
            final ComboBox<DateTimeNames.Kind> kindBox = view.box("namesKindBox");
            kindBox.setValue(DateTimeNames.Kind.QUARTERS);
            assertFalse(view.code().equals(before), before);
        });
    }

    @Test
    void codeOfAMonthSheetFollowsTheShownMonth() throws Exception {
        withCategory(Category.CALENDAR, view -> {
            final var sheet = Views.descendants(view.root()).stream()
                    .filter(n -> n.getStyleClass().contains("month-sheet")).findFirst().orElseThrow();
            view.press("▶");
            assertEquals("no code", view.code());
            view.press("◀");
            sheet.getOnMouseClicked().handle(null);
            assertTrue(view.code().contains("\"2026-11\""), view.code());
            view.press("▶");
            assertTrue(view.code().contains("\"2026-12\""), view.code());
            assertEquals("December 2026", view.label("monthLabel").getText());
            view.press("◀");
            view.press("◀");
            assertTrue(view.code().contains("\"2026-10\""), view.code());
        });
    }

    @Test
    void monthSheetsShowTheirCodeWhenTheyGetTheFocus() throws Exception {
        withCategory(Category.CALENDAR, view -> {
            view.selectTabOf("sheets");
            view.show();
            final var sheets = Views.descendants(view.root()).stream()
                    .filter(n -> n.getStyleClass().contains("month-sheet")).toList();
            assertEquals(3, sheets.size());
            for (final var sheet : sheets) {
                assertTrue(sheet.isFocusTraversable());
                sheet.requestFocus();
                final var tag = sheet.getAccessibleText().substring(sheet.getAccessibleText().indexOf(", ") + 2);
                assertTrue(view.code().contains(JavaCode.locale(Locale.forLanguageTag(tag))), view.code());
            }
        });
    }

    private static List<LocaleProperty> rows(final String value, final String... labels) {
        return List.of(labels).stream().map(label -> LocaleProperty.literal(label, _ -> value,
                locale -> label + value + " " + locale.toLanguageTag())).toList();
    }
}
