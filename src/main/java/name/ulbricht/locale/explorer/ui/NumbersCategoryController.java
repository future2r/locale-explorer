package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.readOnly;
import static name.ulbricht.locale.explorer.ui.Controls.showError;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableView;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.number.NumberFormats;
import name.ulbricht.locale.explorer.number.NumberOptions;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Controller of the "Numbers" category.
public final class NumbersCategoryController implements CategoryController {

    private static final String DEFAULT_VALUE = "-1234567.891";
    private static final String DEFAULT_PATTERN = "#,##0.00;(#,##0.00)";

    private static final List<Suggestion> VALUE_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_VALUE, "suggest.number.default"),
            new Suggestion("0.5", "suggest.number.half"),
            new Suggestion("2.5", "suggest.number.halfEven"),
            new Suggestion("3.5", "suggest.number.halfEven"),
            new Suggestion("0.005", "suggest.number.small"),
            new Suggestion("1e21", "suggest.number.large"),
            new Suggestion("0.30000000000000004", "suggest.number.floatingPoint"),
            new Suggestion("NaN", "suggest.number.special"),
            new Suggestion("-Infinity", "suggest.number.special"));

    private static final List<Suggestion> PATTERN_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_PATTERN, "suggest.numberPattern.parentheses"),
            new Suggestion("#,##,##0.00", "suggest.numberPattern.indian"),
            new Suggestion("##0.##E0", "suggest.numberPattern.engineering"),
            new Suggestion("0000", "suggest.numberPattern.leadingZeros"),
            new Suggestion("#,##0 ‰", "suggest.numberPattern.perMill"),
            new Suggestion("¤¤ #,##0.00", "suggest.numberPattern.isoCurrency"),
            new Suggestion("'#'0", "suggest.numberPattern.quote"),
            new Suggestion("#,##0.0 'kg'", "suggest.numberPattern.unit"));

    private static final List<Suggestion> PARSE_SUGGESTIONS = List.of(
            new Suggestion("1.234,5", "suggest.numberParse.german"),
            new Suggestion("1,234.5", "suggest.numberParse.us"),
            new Suggestion("1 234,5", "suggest.numberParse.french"),
            new Suggestion("-12 %", "suggest.numberParse.percent"),
            new Suggestion("١٬٢٣٤٫٥", "suggest.numberParse.arabic"),
            new Suggestion("12K", "suggest.numberParse.compact"),
            new Suggestion("1E3", "suggest.numberParse.exponent"));

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final List<Subscription> subscriptions = new ArrayList<>();
    private final List<LocaleTable> tables = new ArrayList<>();

    private LocaleTable formats;
    private LocaleTable symbols;
    private LocaleTable patterns;
    private LocaleTable compact;
    private LocaleTable numbering;
    private LocaleTable parsing;
    private SuggestionBox valueSuggestions;
    private SuggestionBox patternSuggestions;
    private SuggestionBox parseSuggestions;
    private Number value = new BigDecimal(DEFAULT_VALUE);
    private String pattern = DEFAULT_PATTERN;

    @FXML
    private CheckBox visualizeCheck;
    @FXML
    private ComboBox<String> valueBox;
    @FXML
    private Spinner<Integer> minIntegerSpinner;
    @FXML
    private Spinner<Integer> minFractionSpinner;
    @FXML
    private Spinner<Integer> maxFractionSpinner;
    @FXML
    private ComboBox<RoundingMode> roundingBox;
    @FXML
    private CheckBox groupingCheck;
    @FXML
    private Label valueError;
    @FXML
    private TableView<LocaleProperty> formatsTable;
    @FXML
    private TableView<LocaleProperty> symbolsTable;
    @FXML
    private ComboBox<String> patternBox;
    @FXML
    private CheckBox localizedCheck;
    @FXML
    private Label patternError;
    @FXML
    private TableView<LocaleProperty> patternsTable;
    @FXML
    private Spinner<Integer> compactFractionSpinner;
    @FXML
    private TableView<LocaleProperty> compactTable;
    @FXML
    private TableView<LocaleProperty> numberingTable;
    @FXML
    private ComboBox<String> parseInputBox;
    @FXML
    private ComboBox<NumberFormats.Kind> parseKindBox;
    @FXML
    private CheckBox strictCheck;
    @FXML
    private CheckBox integerOnlyCheck;
    @FXML
    private TableView<LocaleProperty> parseTable;

    /// Creates the controller.
    ///
    /// @param context the category context
    public NumbersCategoryController(final CategoryContext context) {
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
        final var format = this.resources.getString("number.format");
        this.formats = table(this.formatsTable, format);
        this.symbols = table(this.symbolsTable, this.resources.getString("number.symbol"));
        this.patterns = table(this.patternsTable, this.resources.getString("number.pattern"));
        this.compact = table(this.compactTable, this.resources.getString("number.value"));
        this.numbering = table(this.numberingTable, this.resources.getString("number.numbering"));
        this.parsing = table(this.parseTable, format);

        this.visualizeCheck.selectedProperty()
                .subscribe(selected -> this.tables.forEach(t -> t.setVisualizeSpecialCharacters(selected)));

        initFormats();
        this.symbols.setRows(NumberFormats.symbolRows());
        initPatterns();
        initCompact();
        initParsing();

        this.subscriptions.add(this.state.mainLocaleProperty().subscribe((_, _) -> updateLocales()));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(this::updateLocales));
        updateLocales();
    }

    private LocaleTable table(final TableView<LocaleProperty> view, final String header) {
        final var table = new LocaleTable(view, header, this.context);
        this.tables.add(table);
        return table;
    }

    private void updateLocales() {
        final var locales = this.state.columnLocales();
        this.tables.forEach(table -> table.setLocales(locales));
    }

    // --- Formats -----------------------------------------------------------------------------

    private void initFormats() {
        this.valueBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.valueBox.getStyleClass().add("mono");
        this.valueSuggestions = SuggestionBox.install(this.valueBox, this.context, "number.value",
                VALUE_SUGGESTIONS, text -> {
                    try {
                        this.value = NumberOptions.parseValue(text);
                        showError(this.valueError, null);
                        this.valueSuggestions.remember(text.strip());
                        updateValueDependent();
                    } catch (NumberFormatException _) {
                        showError(this.valueError, Messages.format(this.resources, "common.number.invalid", text));
                    }
                });
        this.valueSuggestions.setValue(DEFAULT_VALUE);

        final var defaults = NumberOptions.DEFAULT;
        Controls.integerSpinner(this.minIntegerSpinner, 1, 20, defaults.minimumIntegerDigits());
        Controls.integerSpinner(this.minFractionSpinner, 0, 20, defaults.minimumFractionDigits());
        Controls.integerSpinner(this.maxFractionSpinner, 0, 20, defaults.maximumFractionDigits());
        this.roundingBox.getItems().setAll(RoundingMode.values());
        this.roundingBox.setValue(defaults.roundingMode());
        for (final var spinner : List.of(this.minIntegerSpinner, this.minFractionSpinner, this.maxFractionSpinner)) {
            spinner.setEditable(true);
            spinner.valueProperty().subscribe((_, _) -> updateFormats());
        }
        this.roundingBox.setOnAction(_ -> updateFormats());
        this.groupingCheck.setOnAction(_ -> updateFormats());
        updateValueDependent();
    }

    private NumberOptions options() {
        return new NumberOptions(this.minIntegerSpinner.getValue(), this.minFractionSpinner.getValue(),
                this.maxFractionSpinner.getValue(), this.roundingBox.getValue(), this.groupingCheck.isSelected());
    }

    private void updateFormats() {
        this.formats.setRows(NumberFormats.formatRows(this.value, options()));
    }

    private void updateValueDependent() {
        if (this.roundingBox.getValue() == null) {
            return;
        }
        updateFormats();
        updatePatterns();
        this.numbering.setRows(NumberFormats.numberingRows(this.value));
    }

    // --- Patterns ----------------------------------------------------------------------------

    private void initPatterns() {
        this.patternBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.patternBox.getStyleClass().add("mono");
        this.patternSuggestions = SuggestionBox.install(this.patternBox, this.context, "number.pattern",
                PATTERN_SUGGESTIONS, text -> {
                    this.pattern = text;
                    if (updatePatterns()) {
                        this.patternSuggestions.remember(text);
                    }
                });
        this.localizedCheck.setOnAction(_ -> updatePatterns());
        // the patterns were already evaluated by initFormats via updateValueDependent
        this.patternSuggestions.show(DEFAULT_PATTERN);
    }

    private boolean updatePatterns() {
        try {
            this.patterns.setRows(NumberFormats.patternRows(this.value, this.pattern,
                    this.localizedCheck.isSelected()));
            showError(this.patternError, null);
            return true;
        } catch (final IllegalArgumentException e) {
            this.patterns.setRows(NumberFormats.patternRows(this.value, null, false));
            showError(this.patternError, Messages.format(this.resources, "number.pattern.invalid", e.getMessage()));
            return false;
        }
    }

    // --- Compact -----------------------------------------------------------------------------

    private void initCompact() {
        this.compactFractionSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 5, 1));
        this.compactFractionSpinner.valueProperty().subscribe(
                digits -> this.compact.setRows(NumberFormats.compactRows(digits)));
    }

    // --- Parsing -----------------------------------------------------------------------------

    private void initParsing() {
        this.parseKindBox.getItems().setAll(NumberFormats.Kind.values());
        this.parseKindBox.setConverter(readOnly(kind -> this.resources.getString("number.kind." + kind.name())));
        this.parseKindBox.setValue(NumberFormats.Kind.NUMBER);
        this.parseKindBox.setOnAction(_ -> updateParsing());
        this.strictCheck.setOnAction(_ -> updateParsing());
        this.integerOnlyCheck.setOnAction(_ -> updateParsing());

        this.parseInputBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.parseSuggestions = SuggestionBox.install(this.parseInputBox, this.context, "number.parse",
                PARSE_SUGGESTIONS, text -> {
                    updateParsing();
                    this.parseSuggestions.remember(text);
                });
        this.parseSuggestions.setValue("1.234,5");
    }

    private void updateParsing() {
        if (this.parseKindBox.getValue() == null) {
            return;
        }
        final var text = Objects.requireNonNullElse(this.parseInputBox.getValue(), "");
        this.parsing.setRows(NumberFormats.parseRows(text, this.parseKindBox.getValue(), this.strictCheck.isSelected(),
                this.integerOnlyCheck.isSelected()));
    }

    // --- Helpers -----------------------------------------------------------------------------
}
