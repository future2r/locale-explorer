package name.ulbricht.locale.explorer.ui;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.calendar.Chronologies;
import name.ulbricht.locale.explorer.calendar.MonthSheet;
import name.ulbricht.locale.explorer.calendar.WeekRules;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Controller of the "Calendar, week" category.
public final class CalendarCategoryController implements CategoryController {

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final List<Subscription> subscriptions = new ArrayList<>();

    private LocaleTable rules;
    private LocaleTable chronologies;
    private LocaleTable turnOfYear;
    private YearMonth month;
    /// The locale of the month sheet focused last, whose code may be shown; `null` before.
    private Locale codeLocale;

    @FXML
    private TableView<LocaleProperty> rulesTable;
    @FXML
    private Button previousMonthButton;
    @FXML
    private Button nextMonthButton;
    @FXML
    private Label monthLabel;
    @FXML
    private CheckBox weekNumbersCheck;
    @FXML
    private FlowPane sheets;
    @FXML
    private TableView<LocaleProperty> chronoTable;
    @FXML
    private Spinner<Integer> yearSpinner;
    @FXML
    private TableView<LocaleProperty> turnTable;

    /// Creates the controller.
    ///
    /// @param context the category context
    public CalendarCategoryController(final CategoryContext context) {
        this.context = context;
        this.state = context.state();
        this.resources = context.resources();
    }

    @Override
    public void dispose() {
        this.subscriptions.forEach(Subscription::unsubscribe);
        this.subscriptions.clear();
    }

    @FXML
    private void initialize() {
        this.rules = new LocaleTable(this.rulesTable, this.resources.getString("common.property"), this.context);
        this.chronologies = new LocaleTable(this.chronoTable, this.resources.getString("calendar.chronology"),
                this.context);
        this.turnOfYear = new LocaleTable(this.turnTable, this.resources.getString("calendar.turn.date"), this.context);

        // The buttons swap places in a right-to-left layout, so the arrows must swap too.
        final var rightToLeft = this.state.getUiLanguage().isRightToLeft();
        initArrow(this.previousMonthButton, rightToLeft ? "▶" : "◀", "calendar.sheet.previous");
        initArrow(this.nextMonthButton, rightToLeft ? "◀" : "▶", "calendar.sheet.next");
        this.month = YearMonth.from(date());
        this.weekNumbersCheck.setOnAction(_ -> updateSheets());

        Controls.integerSpinner(this.yearSpinner, 1900, 2200, Math.clamp(date().getYear(), 1900, 2200));
        this.yearSpinner.valueProperty().subscribe((_, _) -> updateTurnOfYear());

        this.subscriptions.add(this.state.mainLocaleProperty().subscribe((_, _) -> updateLocales()));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(this::updateLocales));
        this.subscriptions.add(this.state.dateTimeProperty().subscribe((oldValue, newValue) -> {
            if (!oldValue.toLocalDate().equals(newValue.toLocalDate())) {
                updateRows();
            }
        }));
        // updateRows() also draws the month sheets
        setColumnLocales();
        updateRows();
    }

    private LocalDate date() {
        return this.state.getDateTime().toLocalDate();
    }

    private void updateLocales() {
        setColumnLocales();
        updateSheets();
    }

    private void setColumnLocales() {
        final var locales = this.state.columnLocales();
        this.rules.setLocales(locales);
        this.chronologies.setLocales(locales);
        this.turnOfYear.setLocales(locales);
    }

    private void updateRows() {
        this.rules.setRows(WeekRules.rows(date()));
        this.chronologies.setRows(Chronologies.rows(date()));
        updateTurnOfYear();
        updateSheets();
    }

    private void updateTurnOfYear() {
        this.turnOfYear.setRows(WeekRules.turnOfYearRows(this.yearSpinner.getValue(),
                this.state.getUiLanguage().locale()));
    }

    // --- Month sheets ------------------------------------------------------------------------

    private void initArrow(final Button button, final String arrow, final String key) {
        final var text = this.resources.getString(key);
        button.setText(arrow);
        button.setTooltip(new Tooltip(text));
        button.setAccessibleText(text);
    }

    @FXML
    private void onPreviousMonth() {
        this.month = this.month.minusMonths(1);
        updateSheets();
    }

    @FXML
    private void onNextMonth() {
        this.month = this.month.plusMonths(1);
        updateSheets();
    }

    @FXML
    private void onToolbarMonth() {
        this.month = YearMonth.from(date());
        updateSheets();
    }

    private void updateSheets() {
        this.monthLabel.setText(MonthSheet.title(this.month, this.state.getUiLanguage().locale()));
        this.sheets.getChildren().setAll(this.state.columnLocales().stream().map(this::sheet).toList());
        if (this.codeLocale != null) {
            this.context.codePanel().update(this, MonthSheet.code(this.month, this.codeLocale));
        }
    }

    private Node sheet(final Locale locale) {
        final var sheet = MonthSheet.of(this.month, locale);
        final var box = new VBox(sheetHeader(sheet.title(), locale), sheetGrid(sheet));
        box.getStyleClass().add("month-sheet");
        box.setNodeOrientation(Controls.orientation(sheet.title(), locale));
        // reachable with the keyboard, like the cells of a table
        box.setFocusTraversable(true);
        box.setAccessibleText(sheet.title() + ", " + locale.toLanguageTag());
        box.focusedProperty().subscribe(focused -> {
            if (focused) {
                showSheetCode(locale);
            }
        });
        box.setOnMouseClicked(_ -> {
            box.requestFocus();
            // the focus does not change if the sheet already has it
            showSheetCode(locale);
        });
        return box;
    }

    private static Node sheetHeader(final String titleText, final Locale locale) {
        final var title = new Label(titleText);
        Controls.applyScriptFont(title, titleText);
        title.getStyleClass().add("result-value");
        final var tag = new Label(locale.toLanguageTag());
        tag.getStyleClass().add("field-label");
        tag.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        final var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        final var header = new HBox(title, spacer, tag);
        header.getStyleClass().add("info-row");
        return header;
    }

    /// Creates the grid: the weekdays in the first row, then one row per week. The week numbers, if
    /// shown, are in the first column.
    private Node sheetGrid(final MonthSheet sheet) {
        final var grid = new GridPane();
        grid.getStyleClass().add("month-grid");
        final var showWeeks = this.weekNumbersCheck.isSelected();
        final var firstDayColumn = showWeeks ? 1 : 0;
        if (showWeeks) {
            grid.add(cell("#", "week-number"), 0, 0);
        }
        for (var i = 0; i < sheet.weekdays().size(); i++) {
            grid.add(cell(sheet.weekdays().get(i), "weekday"), firstDayColumn + i, 0);
        }
        for (var i = 0; i < sheet.weeks().size(); i++) {
            final var week = sheet.weeks().get(i);
            final var row = i + 1;
            if (showWeeks) {
                grid.add(cell(week.number(), "week-number"), 0, row);
            }
            for (var j = 0; j < week.days().size(); j++) {
                final var day = week.days().get(j);
                grid.add(cell(day.text(), dayStyleClass(day)), firstDayColumn + j, row);
            }
        }
        return grid;
    }

    private String dayStyleClass(final MonthSheet.Day day) {
        if (day.date().equals(date())) {
            return "selected-day";
        }
        return day.inMonth() ? "day" : "other-month";
    }

    private void showSheetCode(final Locale locale) {
        this.codeLocale = locale;
        this.context.codePanel().show(this, MonthSheet.code(this.month, locale));
    }

    private static Label cell(final String text, final String styleClass) {
        final var label = new Label(text);
        Controls.applyScriptFont(label, text);
        label.getStyleClass().addAll("month-cell", styleClass);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }
}
