package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Views.context;
import static name.ulbricht.locale.explorer.ui.Views.load;
import static name.ulbricht.locale.explorer.ui.Views.loadMain;
import static name.ulbricht.locale.explorer.ui.Views.node;
import static name.ulbricht.locale.explorer.ui.Views.state;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.Collator;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.stream.Collectors;

import javafx.css.PseudoClass;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;

import name.ulbricht.locale.explorer.datetime.DateTimeNames;
import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.locale.LocaleExtensions;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.Category;
import name.ulbricht.locale.explorer.model.Theme;
import name.ulbricht.locale.explorer.text.JavaCode;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Works with the user interface like a user, without opening a window.
class BehaviorTest {

    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");

    // --- Main window -------------------------------------------------------------------------

    @Test
    void toolbarSetsDateAndTime() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.SYSTEM);
            final var loader = loadMain(state);
            final Parent root = loader.getRoot();
            final var datePicker = (DatePicker) root.lookup("#datePicker");
            datePicker.setValue(LocalDate.of(2027, 1, 2));
            assertEquals(LocalDateTime.of(2027, 1, 2, 14, 35, 7), state.getDateTime());

            final var timeField = (TextField) root.lookup("#timeField");
            enterTime(timeField, "08:15");
            assertEquals(LocalDateTime.of(2027, 1, 2, 8, 15), state.getDateTime());
            assertEquals("08:15:00", timeField.getText());
            enterTime(timeField, "25:00");
            assertEquals(LocalDateTime.of(2027, 1, 2, 8, 15), state.getDateTime());
            assertEquals("25:00", timeField.getText());
            ((MainController) loader.getController()).dispose();
        });
    }

    @Test
    void timeFieldShowsTheTimeInUseAfterLiveMode() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.SYSTEM);
            final var loader = loadMain(state);
            final Parent root = loader.getRoot();
            showStage(root.getScene());
            final var timeField = (TextField) root.lookup("#timeField");
            timeField.requestFocus();
            // like a tick of the clock: the focused field is left alone
            state.setNow(Instant.parse("2026-11-24T10:00:45Z"));
            assertEquals("14:35:07", timeField.getText());
            root.lookup("#liveCheck").requestFocus();
            assertEquals("11:00:45", timeField.getText());
            assertEquals(LocalTime.of(11, 0, 45), state.getDateTime().toLocalTime());

            // an edited time is taken over
            timeField.requestFocus();
            timeField.setText("12:00");
            root.lookup("#liveCheck").requestFocus();
            assertEquals(LocalTime.of(12, 0), state.getDateTime().toLocalTime());
            root.getScene().getWindow().hide();
            ((MainController) loader.getController()).dispose();
        });
    }

    @Test
    void toolbarSetsLocalesAndZone() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.SYSTEM);
            final var loader = loadMain(state);
            final Parent root = loader.getRoot();
            final ComboBox<Locale> mainBox = box(root, "mainLocaleBox");
            enter(mainBox, "ja-JP-u-ca-japanese");
            assertEquals("ja-JP-u-ca-japanese", state.getMainLocale().toLanguageTag());
            enter(mainBox, "!");
            assertEquals("ja-JP-u-ca-japanese", state.getMainLocale().toLanguageTag());
            assertEquals(state.getMainLocale(), mainBox.getValue());

            BehaviorTest.<Locale>box(root, "addCompareBox").setValue(Locale.forLanguageTag("th-TH"));
            assertEquals(List.of("en-US", "ar-EG", "th-TH"),
                    state.getCompareLocales().stream().map(Locale::toLanguageTag).toList());
            final var chips = (HBox) root.lookup("#compareChips");
            ((Button) chips.getChildren().getFirst()).fire();
            assertEquals(List.of("ar-EG", "th-TH"),
                    state.getCompareLocales().stream().map(Locale::toLanguageTag).toList());
            assertEquals(2, chips.getChildren().size());

            final ComboBox<String> zoneBox = box(root, "zoneBox");
            enter(zoneBox, " Asia/Tokyo ");
            assertEquals("Asia/Tokyo", state.getZone().getId());
            enter(zoneBox, "Mars/Olympus");
            assertEquals("Asia/Tokyo", state.getZone().getId());
            assertTrue(zoneBox.getPseudoClassStates().contains(ERROR));
            enter(zoneBox, "+05:30");
            assertEquals("+05:30", state.getZone().getId());
            assertFalse(zoneBox.getPseudoClassStates().contains(ERROR));
            ((MainController) loader.getController()).dispose();
        });
    }

    @Test
    void unusableDatesAreReplacedByTheDateInUse() throws Exception {
        for (final var category : List.of(Category.DATE_TIME, Category.CALENDAR, Category.TIME_ZONES)) {
            FxThread.run(() -> {
                final var state = state(UiLanguage.ENGLISH, category);
                final var date = state.getDateTime().toLocalDate();
                final var loader = loadMain(state);
                final Parent root = loader.getRoot();
                final var datePicker = (DatePicker) root.lookup("#datePicker");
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
                ((MainController) loader.getController()).dispose();
            });
        }
    }

    @Test
    void themeAndFontSizeAreApplied() throws Exception {
        final var defaultLocale = Locale.getDefault();
        // Arabic digits are not valid in a style sheet
        Locale.setDefault(Locale.forLanguageTag("ar-EG"));
        try {
            FxThread.run(() -> {
                final var state = state(UiLanguage.ENGLISH, Category.SYSTEM);
                final var scene = new Scene(new VBox());
                new ThemeManager(scene, state).apply();
                assertFalse(scene.getStylesheets().stream().anyMatch(sheet -> sheet.contains("dark")));
                state.setTheme(Theme.DARK);
                assertTrue(scene.getStylesheets().stream().anyMatch(sheet -> sheet.contains("dark")));
                state.setFontSize(20);
                assertEquals("-fx-font-size: 20px;", scene.getRoot().getStyle());
            });
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }

    @Test
    void liveClockSetsTheCurrentTimeAtOnce() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.SYSTEM);
            final var clock = new LiveClock(state);
            assertEquals(LocalTime.of(14, 35, 7), state.getDateTime().toLocalTime());
            state.setLive(true);
            final var age = Duration.between(state.resolution().resolved().toInstant(), Instant.now());
            assertTrue(age.compareTo(Duration.ofMinutes(1)) < 0, age.toString());
            clock.stop();
        });
    }

    @Test
    void statusMessageIsShownForTheFullDurationAgain() throws Exception {
        FxThread.run(() -> {
            final var label = new Label();
            final var status = new StatusMessage(label);
            status.show("copied");
            status.timer().jumpTo(StatusMessage.DURATION.subtract(javafx.util.Duration.seconds(1)));
            status.show("copied");
            assertEquals(javafx.util.Duration.ZERO, status.timer().getCurrentTime());
            assertEquals("copied", label.getText());
            status.timer().getOnFinished().handle(null);
            assertEquals("", label.getText());
            status.timer().stop();
        });
    }

    @Test
    void errorDialogUsesTheUiLanguageOnly() throws Exception {
        FxThread.run(() -> {
            final var alert = Controls.errorAlert(Messages.bundle(UiLanguage.ENGLISH), "Failed");
            assertEquals("Locale Explorer", alert.getTitle());
            assertNull(alert.getHeaderText());
            assertEquals("Failed", alert.getContentText());
        });
    }

    @Test
    void exportReadsTheTablesOfTheSelectedTab() throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, Category.TIME_ZONES));
            show(view.node());
            final var tabs = (TabPane) view.node().lookup(".category-tabs");
            tabs.getSelectionModel().selectLast();
            view.node().getScene().getRoot().applyCss();
            view.node().getScene().getRoot().layout();
            final var result = VisibleTables.read(view.node()).orElseThrow();
            assertEquals(tabs.getTabs().getLast().getText(), result.tabTitle());
            assertEquals(1, result.tables().size());
            final var table = result.tables().getFirst();
            assertEquals(5, table.headers().size());
            assertTrue(table.rows().stream().anyMatch(row -> row.getFirst().equals("Europe/Berlin")
                    && row.get(1).equals("+01:00")), () -> table.rows().toString());
            hide(view.node());
            view.controller().dispose();
        });
    }

    // --- Tables and code panel ---------------------------------------------------------------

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
            tableView.getSelectionModel().clearAndSelect(1, tableView.getColumns().get(2));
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
            tableView.getSelectionModel().clearAndSelect(0, tableView.getColumns().get(1));
            assertEquals("de-DE", codeArea.getText());
            tableView.getSelectionModel().clearAndSelect(0, tableView.getColumns().get(2));
            assertEquals("no code", codeArea.getText());
            hide(tableView);
        });
    }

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
    void codeOfANameFollowsTheLocaleAndTheKind() throws Exception {
        FxThread.run(() -> {
            final var codeArea = new TextArea();
            final var view = load(state(UiLanguage.ENGLISH, Category.DATE_TIME), codeArea);
            selectTabOf(view, "namesTable");
            show(view.node());
            final var names = Views.table(view.node(), "namesTable");
            // like the first click: the cell gets the focus before the table
            focusCell(names, 2, 1);
            names.requestFocus();
            assertTrue(codeArea.getText().contains("GERMANY") || codeArea.getText().contains("de-DE"),
                    codeArea.getText());

            final ComboBox<Locale> localeBox = box(view.node(), "namesLocaleBox");
            localeBox.requestFocus();
            localeBox.setValue(Locale.forLanguageTag("ar-EG"));
            assertTrue(codeArea.getText().contains("ar-EG"), codeArea.getText());

            final var before = codeArea.getText();
            final ComboBox<DateTimeNames.Kind> kindBox = box(view.node(), "namesKindBox");
            kindBox.setValue(DateTimeNames.Kind.QUARTERS);
            assertFalse(codeArea.getText().equals(before), before);
            hide(view.node());
            view.controller().dispose();
        });
    }

    @Test
    void codeOfTheSelectedRowIsShownAgainWhenTheTableGetsTheFocus() throws Exception {
        FxThread.run(() -> {
            for (final var id : List.of("allTable", "experimentTable", "namesTable")) {
                final var category = switch (id) {
                    case "allTable" -> Category.LOCALE;
                    case "experimentTable" -> Category.SYSTEM;
                    default -> Category.DATE_TIME;
                };
                final var state = state(UiLanguage.ENGLISH, category);
                final var loader = loadMain(state);
                final Parent root = loader.getRoot();
                showStage(root.getScene());
                final var host = root.lookup(".category-host");
                final var codeArea = (TextArea) root.lookup("#codeArea");
                final var hint = codeArea.getText();
                final var tabs = (TabPane) host.lookup(".category-tabs");
                selectTabOf(tabs, id);
                final var table = Views.table(host, id);
                focusCell(table, 3, 1);
                table.getSelectionModel().select(3);
                table.requestFocus();
                final var code = codeArea.getText();
                assertNotEquals(hint, code, id);

                final var tab = tabs.getSelectionModel().getSelectedIndex();
                tabs.requestFocus();
                tabs.getSelectionModel().select(tab == 0 ? 1 : 0);
                assertEquals(hint, codeArea.getText(), id);
                tabs.getSelectionModel().select(tab);
                table.requestFocus();
                assertEquals(code, codeArea.getText(), id);
                root.getScene().getWindow().hide();
                ((MainController) loader.getController()).dispose();
            }
        });
    }

    @Test
    void codeOfAMonthSheetFollowsTheShownMonth() throws Exception {
        FxThread.run(() -> {
            final var codeArea = new TextArea();
            final var view = load(state(UiLanguage.ENGLISH, Category.CALENDAR), codeArea);
            final var sheet = Views.descendants(view.node()).stream()
                    .filter(n -> n.getStyleClass().contains("month-sheet")).findFirst().orElseThrow();
            press(view, "▶");
            assertEquals("no code", codeArea.getText());
            press(view, "◀");
            sheet.getOnMouseClicked().handle(null);
            assertTrue(codeArea.getText().contains("\"2026-11\""), codeArea.getText());
            press(view, "▶");
            assertTrue(codeArea.getText().contains("\"2026-12\""), codeArea.getText());
            assertEquals("December 2026", node(view.node(), "monthLabel", Label.class).getText());
            press(view, "◀");
            press(view, "◀");
            assertTrue(codeArea.getText().contains("\"2026-10\""), codeArea.getText());
            view.controller().dispose();
        });
    }

    @Test
    void monthSheetsShowTheirCodeWhenTheyGetTheFocus() throws Exception {
        FxThread.run(() -> {
            final var codeArea = new TextArea();
            final var view = load(state(UiLanguage.ENGLISH, Category.CALENDAR), codeArea);
            selectTabOf(view, "sheets");
            show(view.node());
            final var sheets = Views.descendants(view.node()).stream()
                    .filter(n -> n.getStyleClass().contains("month-sheet")).toList();
            assertEquals(3, sheets.size());
            for (final var sheet : sheets) {
                assertTrue(sheet.isFocusTraversable());
                sheet.requestFocus();
                final var tag = sheet.getAccessibleText().substring(sheet.getAccessibleText().indexOf(", ") + 2);
                assertTrue(codeArea.getText().contains(JavaCode.locale(Locale.forLanguageTag(tag))),
                        codeArea.getText());
            }
            hide(view.node());
            view.controller().dispose();
        });
    }

    @Test
    void cellsHaveTheDirectionOfTheirText() throws Exception {
        FxThread.run(() -> {
            final var tableView = new TableView<LocaleProperty>();
            final var table = new LocaleTable(tableView, "label",
                    context(state(UiLanguage.ENGLISH, Category.SYSTEM), new TextArea()));
            table.setLocales(List.of(Locale.forLanguageTag("sd-IN"), Locale.forLanguageTag("pa-PK")));
            table.setRows(List.of(LocaleProperty.literal("name", locale -> locale.getDisplayName(locale), _ -> "")));
            show(new VBox(tableView));
            tableView.applyCss();
            tableView.layout();
            final var orientations = tableView.lookupAll(".table-cell").stream().map(TableCell.class::cast)
                    .filter(c -> c.getTableColumn() != null && c.getTableColumn().getUserData() != null && !c.isEmpty())
                    .collect(Collectors.toMap(c -> c.getTableColumn().getText(), Node::getNodeOrientation));
            assertEquals(Map.of("sd-IN", NodeOrientation.RIGHT_TO_LEFT, "pa-PK", NodeOrientation.LEFT_TO_RIGHT),
                    orientations);
            hide(tableView);
        });
    }

    @Test
    void specialCharactersAreMarkedInPlace() throws Exception {
        FxThread.run(() -> {
            final var flow = MarkedText.of("\u22121\u00A0234\u200E");
            assertEquals(List.of("mark-minus-sign", "mark-space", "mark-no-break-space", "mark-bar",
                            "mark-direction-mark"),
                    flow.getChildren().stream().flatMap(n -> n.getStyleClass().stream())
                            .filter(name -> name.startsWith("mark-")).toList());
        });
    }

    // --- Inputs ------------------------------------------------------------------------------

    @Test
    void emptySkeletonRemovesTheError() throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, Category.DATE_TIME));
            final ComboBox<String> box = box(view.node(), "skeletonBox");
            final var error = node(view.node(), "skeletonError", Label.class);
            enter(box, "xyz");
            assertTrue(error.isVisible());
            enter(box, "");
            assertFalse(error.isVisible());
            view.controller().dispose();
        });
    }

    @Test
    void enteredTextsAreRememberedIfTheyAreValid() throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, Category.DATE_TIME));
            final ComboBox<String> box = box(view.node(), "patternBox");
            enter(box, "uuuu'x'");
            enter(box, "'unfinished");
            assertEquals("uuuu'x'", box.getItems().getFirst());
            assertEquals("'unfinished", box.getValue());
            assertEquals("uuuu'x'", Views.store().loadHistory("datetime.pattern").getFirst());
            view.controller().dispose();
        });
    }

    @Test
    void gapSuggestionsFollowTheToolbarAndKeepTheInput() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.TIME_ZONES);
            state.setDateTime(LocalDateTime.of(2026, 1, 15, 12, 0));
            final var view = load(state);
            selectTabOf(view, "resolutionTable");
            show(view.node());
            final ComboBox<String> box = box(view.node(), "localDateTimeBox");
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
            hide(view.node());
            view.controller().dispose();
        });
    }

    @Test
    void filtersOfTheLocaleListCombine() throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.GERMAN, Category.LOCALE));
            final var table = Views.table(view.node(), "allTable");
            final var all = table.getItems().size();
            final var filter = node(view.node(), "filterField", TextField.class);
            filter.setText(" ÄGYPT ");
            assertEquals(List.of("ar-Arab-EG", "ar-EG"), Views.cells(table, "allTagColumn"));
            filter.setText("日本語");
            assertEquals(List.of("ja", "ja-JP"), Views.cells(table, "allTagColumn").stream().limit(2).toList());
            node(view.node(), "withRegionCheck", CheckBox.class).setSelected(true);
            assertFalse(Views.cells(table, "allTagColumn").contains("ja"));
            filter.setText("");
            node(view.node(), "rtlOnlyCheck", CheckBox.class).setSelected(true);
            final var tags = Views.cells(table, "allTagColumn");
            assertTrue(tags.contains("ar-EG") && tags.contains("he-IL") && !tags.contains("ar"), tags.toString());
            assertFalse(tags.contains("de-DE"), tags.toString());
            final var count = node(view.node(), "countLabel", Label.class).getText();
            assertTrue(count.contains(String.valueOf(tags.size())) && tags.size() < all, count);
            view.controller().dispose();
        });
    }

    @Test
    void filtersOfTheZoneListCombine() throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, Category.TIME_ZONES));
            final var table = Views.table(view.node(), "allTable");
            node(view.node(), "unusualCheck", CheckBox.class).setSelected(true);
            final var unusual = Views.cells(table, "allIdColumn");
            assertTrue(unusual.contains("Asia/Kolkata") && unusual.contains("Australia/Adelaide"), unusual.toString());
            assertFalse(unusual.contains("Europe/Berlin"), unusual.toString());
            node(view.node(), "dstCheck", CheckBox.class).setSelected(true);
            final var both = Views.cells(table, "allIdColumn");
            assertTrue(both.contains("Australia/Adelaide") && !both.contains("Asia/Kolkata"), both.toString());
            node(view.node(), "filterField", TextField.class).setText("ADELAIDE");
            assertEquals(List.of("Australia/Adelaide"), Views.cells(table, "allIdColumn"));
            view.controller().dispose();
        });
    }

    @Test
    void jvmDefaultsAreAppliedAndReset() throws Exception {
        final var displayLocale = Locale.getDefault(Locale.Category.DISPLAY);
        final var formatLocale = Locale.getDefault(Locale.Category.FORMAT);
        final var zone = TimeZone.getDefault();
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, Category.SYSTEM));
            final ComboBox<Locale> localeBox = box(view.node(), "defaultLocaleBox");
            final ComboBox<Object> scopeBox = box(view.node(), "scopeBox");
            final ComboBox<String> zoneBox = box(view.node(), "defaultZoneBox");
            localeBox.setValue(Locale.forLanguageTag("ar-EG"));
            scopeBox.setValue(scopeBox.getItems().stream().filter(scope -> "FORMAT".equals(scope.toString()))
                    .findFirst().orElseThrow());
            zoneBox.setValue("Asia/Tokyo");
            press(view, Messages.bundle(UiLanguage.ENGLISH).getString("system.change.apply"));
            assertEquals(Locale.forLanguageTag("ar-EG"), Locale.getDefault(Locale.Category.FORMAT));
            assertEquals(displayLocale, Locale.getDefault(Locale.Category.DISPLAY));
            assertEquals("Asia/Tokyo", TimeZone.getDefault().getID());

            zoneBox.setValue("Mars/Olympus");
            press(view, Messages.bundle(UiLanguage.ENGLISH).getString("system.change.apply"));
            assertEquals("Asia/Tokyo", TimeZone.getDefault().getID());

            press(view, Messages.bundle(UiLanguage.ENGLISH).getString("system.change.reset"));
            assertEquals(formatLocale, Locale.getDefault(Locale.Category.FORMAT));
            assertEquals(zone, TimeZone.getDefault());
            assertEquals(zone.getID(), zoneBox.getValue());
            view.controller().dispose();
        });
    }

    @Test
    void currencySymbolsStaySortedForAnotherLocale() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.CURRENCY);
            final var view = load(state);
            final var table = Views.table(view.node(), "allTable");
            Views.sort(table, "allSymbolColumn");
            for (final var locale : List.of(Locale.JAPAN, Locale.forLanguageTag("ar-EG"))) {
                state.setMainLocale(locale);
                final var symbols = Views.cells(table, "allSymbolColumn").stream().map(Object::toString).toList();
                assertEquals(symbols.stream().sorted(Collator.getInstance()).toList(), symbols);
            }
            view.controller().dispose();
        });
    }

    @Test
    void extensionsAreAddedToTheMainLocale() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.LOCALE);
            final var view = load(state);
            final var boxes = Views.descendants(node(view.node(), "extGrid", GridPane.class)).stream()
                    .filter(ComboBox.class::isInstance).map(ComboBox.class::cast).toList();
            final var numberBox = boxes.get(LocaleExtensions.KEYS.indexOf("nu"));
            final var result = node(view.node(), "extResultLabel", Label.class);
            final var error = node(view.node(), "extErrorLabel", Label.class);
            enter(numberBox, "thai");
            assertEquals("de-DE-u-nu-thai", result.getText());
            enter(numberBox, "!");
            assertEquals("", result.getText());
            assertTrue(error.isVisible());
            enter(numberBox, "arab");
            assertFalse(error.isVisible());
            press(view, "Add to comparison");
            assertEquals("de-DE-u-nu-arab", state.getCompareLocales().getLast().toLanguageTag());
            press(view, "Use as main locale");
            assertEquals("de-DE-u-nu-arab", state.getMainLocale().toLanguageTag());
            assertEquals("arab", numberBox.getValue());
            view.controller().dispose();
        });
    }

    @Test
    void priorityListIsMatched() throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, Category.LOCALE));
            final ComboBox<String> box = box(view.node(), "priorityBox");
            final var lookup = node(view.node(), "lookupLabel", Label.class);
            final var error = node(view.node(), "matchErrorLabel", Label.class);
            enter(box, "xx, fr-CH;q=0.5");
            assertEquals("fr-CH", lookup.getText());
            assertEquals(List.of("xx", "fr-ch"),
                    Views.cells(Views.table(view.node(), "rangesTable"), "rangeColumn"));
            enter(box, "de;q=5");
            assertTrue(error.isVisible());
            assertEquals("", lookup.getText());
            view.controller().dispose();
        });
    }

    @Test
    void worldClockZonesAreAddedRemovedAndStored() throws Exception {
        FxThread.run(() -> {
            final var view = load(state(UiLanguage.ENGLISH, Category.TIME_ZONES));
            final var table = Views.table(view.node(), "worldTable");
            final ComboBox<String> box = box(view.node(), "addZoneBox");
            final var before = table.getItems().size();
            for (final var text : List.of("Asia/Tehran", "Asia/Tehran", "Mars/Olympus")) {
                box.setValue(text);
                press(view, "Add");
                assertEquals(before + 1, table.getItems().size());
            }
            assertTrue(box.getPseudoClassStates().contains(ERROR));
            assertEquals("Asia/Tehran", Views.store().loadWorldZones(List.of()).getLast().getId());

            press(view, "Remove selected");
            assertEquals(before + 1, table.getItems().size(), "nothing selected");
            selectCell(table, before);
            press(view, "Remove selected");
            assertEquals(before, table.getItems().size());
            assertEquals(before, Views.store().loadWorldZones(List.of()).size());
            view.controller().dispose();
        });
    }

    // --- Helpers -----------------------------------------------------------------------------
    private static <S> void selectCell(final TableView<S> table, final int row) {
        table.getSelectionModel().clearAndSelect(row, table.getColumns().getFirst());
    }

    private static void showStage(final Scene scene) {
        final var stage = new Stage();
        stage.setScene(scene);
        stage.show();
        stage.requestFocus();
    }

    /// Presses the button with a text.
    private static void press(final CategoryViews.View view, final String text) {
        Views.descendants(view.node()).stream()
                .filter(n -> n instanceof Button button && text.equals(button.getText()))
                .map(Button.class::cast).findFirst().orElseThrow().fire();
    }


    private static List<LocaleProperty> rows(final String value, final String... labels) {
        return List.of(labels).stream().map(label -> LocaleProperty.literal(label, _ -> value,
                locale -> label + value + " " + locale.toLanguageTag())).toList();
    }

    private static void enterTime(final TextField field, final String text) {
        field.setText(text);
        field.getOnAction().handle(null);
    }

    private static void enter(final ComboBox<?> box, final String text) {
        box.getEditor().setText(text);
        box.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
    }

    private static <S> void focusCell(final TableView<S> table, final int row, final int column) {
        table.getFocusModel().focus(row, table.getColumns().get(column));
    }

    @SuppressWarnings("unchecked")
    private static <T> ComboBox<T> box(final Node root, final String id) {
        return node(root, id, ComboBox.class);
    }

    private static void selectTabOf(final CategoryViews.View view, final String nodeId) {
        selectTabOf((TabPane) Views.descendants(view.node()).stream().filter(TabPane.class::isInstance)
                .findFirst().orElseThrow(), nodeId);
    }

    private static void selectTabOf(final TabPane tabs, final String nodeId) {
        tabs.getSelectionModel().select(tabs.getTabs().stream()
                .filter(tab -> Views.descendants(tab.getContent()).stream().anyMatch(n -> nodeId.equals(n.getId())))
                .findFirst().orElseThrow());
    }

    /// Shows a node on the headless platform, so that it can have the focus.
    private static void show(final Node node) {
        showStage(new Scene((Parent) node, 1100, 720));
    }

    private static void hide(final Node node) {
        node.getScene().getWindow().hide();
    }
}
