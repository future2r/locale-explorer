package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.showError;
import static name.ulbricht.locale.explorer.ui.Controls.readOnly;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.datetime.DateTimeFormats;
import name.ulbricht.locale.explorer.datetime.DateTimeNames;
import name.ulbricht.locale.explorer.datetime.DateTimeParsing;
import name.ulbricht.locale.explorer.datetime.LegacyDateFormats;
import name.ulbricht.locale.explorer.datetime.TemporalKind;
import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Controller of the "Date and time" category.
public final class DateTimeCategoryController implements CategoryController {

    private static final PseudoClass DIFFERS = PseudoClass.getPseudoClass("differs");

    private static final List<String> PRESET_SKELETONS =
            List.of("yMMMEd", "yMMMMd", "yMd", "MMMd", "yQQQ", "Hm", "jm", "jmsv", "Bhm", "GGGGGyMd");

    private static final List<Suggestion> SKELETON_SUGGESTIONS = List.of(
            new Suggestion("yMMMEd", "suggest.skeleton.weekdayDate"),
            new Suggestion("yMMMMd", "suggest.skeleton.longDate"),
            new Suggestion("yMd", "suggest.skeleton.numericDate"),
            new Suggestion("MMMd", "suggest.skeleton.withoutYear"),
            new Suggestion("yQQQ", "suggest.skeleton.quarter"),
            new Suggestion("Hm", "suggest.skeleton.hour24"),
            new Suggestion("jm", "suggest.skeleton.preferredHour"),
            new Suggestion("jmsv", "suggest.skeleton.genericZone"),
            new Suggestion("Bhm", "suggest.skeleton.dayPeriod"),
            new Suggestion("GGGGGyMd", "suggest.skeleton.era"));

    private static final List<Suggestion> PATTERN_SUGGESTIONS = List.of(
            new Suggestion("EEEE, d. MMMM uuuu", "suggest.pattern.long"),
            new Suggestion("dd.MM.YYYY", "suggest.pattern.weekYearTrap"),
            new Suggestion("uuuu-'W'ww-e", "suggest.pattern.week"),
            new Suggestion("h:mm B", "suggest.pattern.dayPeriod"),
            new Suggestion("QQQQ uuuu", "suggest.pattern.quarter"),
            new Suggestion("uuuu-MM-dd'T'HH:mm:ssXXX", "suggest.pattern.iso"),
            new Suggestion("LLLL / d MMMM", "suggest.pattern.standalone"),
            new Suggestion("zzzz (VV)", "suggest.pattern.zone"));

    private static final List<Suggestion> PARSE_SUGGESTIONS = List.of(
            new Suggestion("24.11.26", "suggest.parse.german"),
            new Suggestion("11/24/26", "suggest.parse.us"),
            new Suggestion("24 nov. 2026", "suggest.parse.french"),
            new Suggestion("2026-02-30", "suggest.parse.invalidDate"),
            new Suggestion("١٢/١١/٢٠٢٦", "suggest.parse.arabicDigits"));

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final List<Subscription> subscriptions = new ArrayList<>();

    private LocaleTable styles;
    private LocaleTable skeletons;
    private LocaleTable patterns;
    private LocaleTable parsing;
    private LocaleTable legacy;
    private SuggestionBox skeletonSuggestions;
    private SuggestionBox patternSuggestions;
    private SuggestionBox parseSuggestions;
    private String skeleton = "yMMMEd";
    private String pattern = "EEEE, d. MMMM uuuu";

    @FXML
    private ComboBox<TemporalKind> kindBox;
    @FXML
    private CheckBox matrixCheck;
    @FXML
    private CheckBox patternsCheck;
    @FXML
    private TableView<LocaleProperty> stylesTable;
    @FXML
    private ComboBox<String> skeletonBox;
    @FXML
    private Label skeletonError;
    @FXML
    private TableView<LocaleProperty> skeletonTable;
    @FXML
    private ComboBox<String> patternBox;
    @FXML
    private Label patternError;
    @FXML
    private TableView<LocaleProperty> patternTable;
    @FXML
    private ComboBox<Locale> namesLocaleBox;
    @FXML
    private ComboBox<DateTimeNames.Kind> namesKindBox;
    @FXML
    private TableView<TemporalAccessor> namesTable;
    @FXML
    private ComboBox<String> parseInputBox;
    @FXML
    private ComboBox<DateTimeParsing.Parser> parserBox;
    @FXML
    private ComboBox<ResolverStyle> resolverBox;
    @FXML
    private TableView<LocaleProperty> parseTable;
    @FXML
    private TableView<LocaleProperty> legacyTable;

    /// Creates the controller.
    ///
    /// @param context the category context
    public DateTimeCategoryController(final CategoryContext context) {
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
        final var format = this.resources.getString("datetime.format");
        this.styles = new LocaleTable(this.stylesTable, format, this.context);
        this.skeletons = new LocaleTable(this.skeletonTable, format, this.context);
        this.patterns = new LocaleTable(this.patternTable, format, this.context);
        this.parsing = new LocaleTable(this.parseTable, format, this.context);
        this.legacy = new LocaleTable(this.legacyTable, format, this.context);

        initStyles();
        initSkeletons();
        initPatterns();
        initNames();
        initParsing();

        this.subscriptions.add(this.state.mainLocaleProperty().subscribe((_, _) -> updateLocales()));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(this::updateLocales));
        this.subscriptions.add(this.state.dateTimeProperty().subscribe((_, _) -> updateRows()));
        this.subscriptions.add(this.state.zoneProperty().subscribe((_, _) -> updateRows()));
        updateLocales();
        updateRows();
    }

    private ZonedDateTime dateTime() {
        return this.state.resolution().resolved();
    }

    private void updateLocales() {
        final var locales = this.state.columnLocales();
        for (final var table : List.of(this.styles, this.skeletons, this.patterns, this.parsing, this.legacy)) {
            table.setLocales(locales);
        }
        final var selected = this.namesLocaleBox.getValue();
        this.namesLocaleBox.getItems().setAll(locales);
        this.namesLocaleBox.setValue(selected != null && locales.contains(selected) ? selected : locales.getFirst());
    }

    private void updateRows() {
        updateStyles();
        updateSkeletons();
        updatePatterns();
        updateParsing();
        this.legacy.setRows(LegacyDateFormats.rows(dateTime()));
    }

    // --- Format styles -----------------------------------------------------------------------

    private void initStyles() {
        this.kindBox.getItems().setAll(TemporalKind.values());
        this.kindBox.setConverter(readOnly(TemporalKind::typeName));
        this.kindBox.setValue(TemporalKind.ZONED_DATE_TIME);
        this.kindBox.setOnAction(_ -> updateStyles());
        this.matrixCheck.setOnAction(_ -> updateStyles());
        this.patternsCheck.setOnAction(_ -> updateStyles());
    }

    private void updateStyles() {
        this.styles.setRows(DateTimeFormats.styleRows(dateTime(), this.kindBox.getValue(),
                this.matrixCheck.isSelected(), this.patternsCheck.isSelected()));
    }

    // --- Skeletons ---------------------------------------------------------------------------

    private void initSkeletons() {
        this.skeletonBox.getStyleClass().add("mono");
        this.skeletonBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.skeletonSuggestions = SuggestionBox.install(this.skeletonBox, this.context, "datetime.skeleton",
                SKELETON_SUGGESTIONS, value -> {
                    this.skeleton = value.strip();
                    if (updateSkeletons()) {
                        this.skeletonSuggestions.remember(this.skeleton);
                    }
                });
        this.skeletonSuggestions.show(this.skeleton);
    }

    private boolean updateSkeletons() {
        final var list = new ArrayList<String>();
        var valid = true;
        showError(this.skeletonError, null);
        if (!this.skeleton.isEmpty()) {
            try {
                DateTimeFormatter.ofLocalizedPattern(this.skeleton);
                list.add(this.skeleton);
            } catch (final IllegalArgumentException e) {
                valid = false;
                showError(this.skeletonError, Messages.format(this.resources, "datetime.skeleton.invalid",
                        e.getMessage()));
            }
        }
        PRESET_SKELETONS.stream().filter(preset -> !list.contains(preset)).forEach(list::add);
        this.skeletons.setRows(DateTimeFormats.skeletonRows(dateTime(), list));
        return valid;
    }

    // --- Pattern -----------------------------------------------------------------------------

    private void initPatterns() {
        this.patternBox.getStyleClass().add("mono");
        this.patternBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.patternSuggestions = SuggestionBox.install(this.patternBox, this.context, "datetime.pattern",
                PATTERN_SUGGESTIONS, value -> {
                    this.pattern = value;
                    if (updatePatterns()) {
                        this.patternSuggestions.remember(this.pattern);
                        updateParsers();
                    }
                });
        this.patternSuggestions.show(this.pattern);
    }

    private boolean updatePatterns() {
        try {
            DateTimeFormatter.ofPattern(this.pattern);
            showError(this.patternError, null);
            this.patterns.setRows(DateTimeFormats.patternRows(dateTime(), this.pattern));
            return true;
        } catch (final IllegalArgumentException e) {
            showError(this.patternError, Messages.format(this.resources, "datetime.pattern.invalid", e.getMessage()));
            this.patterns.setRows(DateTimeFormats.patternRows(dateTime(), null));
            return false;
        }
    }

    // --- Names -------------------------------------------------------------------------------

    private void initNames() {
        this.namesLocaleBox.setConverter(readOnly(Locale::toLanguageTag));
        this.namesLocaleBox.setOnAction(_ -> {
            this.namesTable.refresh();
            this.context.codePanel().update(this.namesTable, nameCode());
        });
        this.namesKindBox.getItems().setAll(DateTimeNames.Kind.values());
        this.namesKindBox.setConverter(readOnly(kind -> this.resources.getString(switch (kind) {
            case MONTHS -> "datetime.names.months";
            case DAYS_OF_WEEK -> "datetime.names.daysOfWeek";
            case ERAS -> "datetime.names.eras";
            case AM_PM -> "datetime.names.amPm";
            case QUARTERS -> "datetime.names.quarters";
        })));
        // a value listener, not onAction: the action event needs the skin, which does not exist yet
        this.namesKindBox.valueProperty().subscribe(kind -> {
            if (kind != null) {
                this.namesTable.getItems().setAll(kind.samples());
                this.context.codePanel().update(this.namesTable, nameCode());
            }
        });

        initNamesTable();
        this.namesKindBox.setValue(DateTimeNames.Kind.MONTHS);
    }

    private void initNamesTable() {
        final var numberColumn = new TableColumn<TemporalAccessor, String>(
                this.resources.getString("datetime.names.number"));
        numberColumn.setSortable(false);
        numberColumn.setPrefWidth(60);
        numberColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                String.valueOf(this.namesKindBox.getValue().number(features.getValue()))));
        final var columns = new ArrayList<TableColumn<TemporalAccessor, ?>>();
        columns.add(numberColumn);
        for (final var style : DateTimeNames.STYLES) {
            columns.add(nameColumn(style));
        }
        this.namesTable.getColumns().setAll(columns);
        this.namesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        this.namesTable.getSelectionModel().setCellSelectionEnabled(true);
        this.context.codePanel().follow(this.namesTable, this.namesTable.getFocusModel().focusedCellProperty(),
                this::nameCode);
    }

    /// Returns the Java code of the focused name, or `null` if there is none.
    private String nameCode() {
        final var position = this.namesTable.getFocusModel().getFocusedCell();
        if (position == null || position.getRow() < 0 || position.getRow() >= this.namesTable.getItems().size()) {
            return null;
        }
        // the column with the numbers has no style
        if (position.getTableColumn() != null
                && position.getTableColumn().getUserData() instanceof final TextStyle style) {
            final var sample = this.namesTable.getItems().get(position.getRow());
            return this.namesKindBox.getValue().code(sample, style, this.namesLocaleBox.getValue());
        }
        return null;
    }

    private TableColumn<TemporalAccessor, String> nameColumn(final TextStyle style) {
        final var column = new TableColumn<TemporalAccessor, String>(style.name());
        column.setUserData(style);
        column.setSortable(false);
        column.setPrefWidth(130);
        column.setCellValueFactory(features -> new ReadOnlyStringWrapper(name(features.getValue(), style)));
        column.setCellFactory(_ -> new NameCell(style));
        return column;
    }

    /// Shows a name; a standalone form is highlighted if it differs from the normal form.
    private final class NameCell extends TableCell<TemporalAccessor, String> {

        private final TextStyle style;

        NameCell(final TextStyle style) {
            this.style = style;
        }

        @Override
        protected void updateItem(final String item, final boolean empty) {
            super.updateItem(item, empty);
            final var locale = DateTimeCategoryController.this.namesLocaleBox.getValue();
            setText(empty ? null : item);
            Controls.applyScriptFont(this, empty ? null : item);
            setNodeOrientation(locale == null ? NodeOrientation.INHERIT : Controls.orientation(item, locale));
            final var sample = Controls.rowItem(this);
            pseudoClassStateChanged(DIFFERS, sample != null && this.style.isStandalone()
                    && !item.equals(name(sample, this.style.asNormal())));
        }
    }

    private String name(final TemporalAccessor sample, final TextStyle style) {
        final var locale = this.namesLocaleBox.getValue();
        if (locale == null) {
            return "";
        }
        try {
            return this.namesKindBox.getValue().name(sample, style, locale);
        } catch (final RuntimeException e) {
            return "⚠ " + e.getMessage();
        }
    }

    // --- Parsing -----------------------------------------------------------------------------

    private void initParsing() {
        this.parseInputBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.parseSuggestions = SuggestionBox.install(this.parseInputBox, this.context, "datetime.parse",
                PARSE_SUGGESTIONS, value -> {
                    updateParsing();
                    this.parseSuggestions.remember(value);
                });
        this.parseSuggestions.show("24.11.26");

        this.parserBox.setConverter(readOnly(parser -> parser.literal()
                ? parser.labelKey()
                : Messages.format(this.resources, parser.labelKey(), parser.labelArgs().toArray())));
        this.parserBox.setOnAction(_ -> updateParsing());
        updateParsers();

        this.resolverBox.getItems().setAll(ResolverStyle.values());
        this.resolverBox.setValue(ResolverStyle.SMART);
        this.resolverBox.setOnAction(_ -> updateParsing());
    }

    private void updateParsers() {
        final var selectedIndex = this.parserBox.getSelectionModel().getSelectedIndex();
        final var parsers = new ArrayList<>(DateTimeParsing.Parser.standard());
        parsers.add(DateTimeParsing.Parser.ofPattern(this.pattern));
        this.parserBox.getItems().setAll(parsers);
        this.parserBox.getSelectionModel().select(Math.clamp(selectedIndex, 0, parsers.size() - 1));
    }

    private void updateParsing() {
        if (this.parserBox.getValue() == null || this.resolverBox.getValue() == null) {
            return;
        }
        this.parsing.setRows(DateTimeParsing.rows(Controls.text(this.parseInputBox), this.parserBox.getValue(),
                this.resolverBox.getValue(), dateTime()));
    }
}
