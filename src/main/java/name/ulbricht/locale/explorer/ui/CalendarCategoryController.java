package name.ulbricht.locale.explorer.ui;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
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
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.calendar.Chronologies;
import name.ulbricht.locale.explorer.calendar.MonthSheet;
import name.ulbricht.locale.explorer.calendar.WeekRules;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.text.JavaCode;
import name.ulbricht.locale.explorer.text.LocaleProperty;
import name.ulbricht.locale.explorer.text.TextDirection;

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
        final var year = this.yearSpinner.getValue() == null ? date().getYear() : this.yearSpinner.getValue();
        this.turnOfYear.setRows(WeekRules.turnOfYearRows(year, this.state.getUiLanguage().locale()));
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
        if (this.month == null) {
            return;
        }
        this.monthLabel.setText(DateTimeFormatter.ofPattern("LLLL y").localizedBy(this.state.getUiLanguage().locale())
                .format(this.month.atDay(1)));
        this.sheets.getChildren().setAll(this.state.columnLocales().stream().map(this::sheet).toList());
    }

    private Node sheet(final Locale locale) {
        final var sheet = MonthSheet.of(this.month, locale);
        final var showWeeks = this.weekNumbersCheck.isSelected();
        final var offset = showWeeks ? 1 : 0;

        final var grid = new GridPane();
        grid.getStyleClass().add("month-grid");
        if (showWeeks) {
            grid.add(cell("#", "week-number"), 0, 0);
        }
        for (var i = 0; i < sheet.weekdays().size(); i++) {
            grid.add(cell(sheet.weekdays().get(i), "weekday"), i + offset, 0);
        }
        final var today = date();
        for (var row = 0; row < sheet.weeks().size(); row++) {
            final var week = sheet.weeks().get(row);
            if (showWeeks) {
                grid.add(cell(week.number(), "week-number"), 0, row + 1);
            }
            for (var column = 0; column < week.days().size(); column++) {
                final var day = week.days().get(column);
                final var styleClass = day.date().equals(today) ? "selected-day"
                        : day.inMonth() ? "day" : "other-month";
                grid.add(cell(day.text(), styleClass), column + offset, row + 1);
            }
        }

        final var title = new Label(sheet.title());
        Controls.applyScriptFont(title, sheet.title());
        title.getStyleClass().add("result-value");
        final var tag = new Label(locale.toLanguageTag());
        tag.getStyleClass().add("field-label");
        tag.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        final var spacer = new Region();
        HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        final var header = new HBox(title, spacer, tag);
        header.getStyleClass().add("info-row");

        final var box = new VBox(header, grid);
        box.getStyleClass().add("month-sheet");
        box.setNodeOrientation(TextDirection.isRightToLeft(locale)
                ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
        box.setOnMouseClicked(_ -> this.context.codeSink().accept(JavaCode.withLocale(locale,
                "var fields = WeekFields.of(locale);",
                "var first = YearMonth.parse(" + JavaCode.string(this.month.toString()) + ").atDay(1)",
                "        .with(TemporalAdjusters.previousOrSame(fields.getFirstDayOfWeek()));",
                "DateTimeFormatter.ofPattern(\"d\").localizedBy(locale).format(first);",
                "first.get(fields.weekOfWeekBasedYear());")));
        return box;
    }

    private static Label cell(final String text, final String styleClass) {
        final var label = new Label(text);
        Controls.applyScriptFont(label, text);
        label.getStyleClass().addAll("month-cell", styleClass);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }
}
