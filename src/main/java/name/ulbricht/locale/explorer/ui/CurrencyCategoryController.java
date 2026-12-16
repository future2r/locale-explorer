package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.showError;
import static name.ulbricht.locale.explorer.ui.Controls.readOnly;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Predicate;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.currency.Currencies;
import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.number.NumberOptions;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Controller of the "Currency" category.
public final class CurrencyCategoryController implements CategoryController {

    private static final String DEFAULT_AMOUNT = "-1234.567";
    private static final String FROM_LOCALE = "";
    private static final int UNCHANGED_DIGITS = -2;
    private static final int ALL_DIGITS = -99;

    private static final List<Suggestion> AMOUNT_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_AMOUNT, "suggest.currency.default"),
            new Suggestion("0.5", "suggest.currency.half"),
            new Suggestion("1234567.891", "suggest.currency.large"),
            new Suggestion("0.005", "suggest.currency.small"));

    private enum SymbolLocales {
        COLUMNS, ENGLISH
    }

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final Locale uiLocale;
    private final List<Subscription> subscriptions = new ArrayList<>();
    private final List<LocaleTable> tables = new ArrayList<>();
    private final List<Currency> currencies = Currencies.all();

    private LocaleTable formats;
    private LocaleTable localeCurrency;
    private LocaleTable symbols;
    private SuggestionBox amountSuggestions;
    private BigDecimal amount = new BigDecimal(DEFAULT_AMOUNT);
    private FilterTable<Currency> all;

    @FXML
    private CheckBox visualizeCheck;
    @FXML
    private ComboBox<String> amountBox;
    @FXML
    private ComboBox<String> currencyBox;
    @FXML
    private ComboBox<Integer> digitsBox;
    @FXML
    private Label amountError;
    @FXML
    private TableView<LocaleProperty> formatsTable;
    @FXML
    private TableView<LocaleProperty> localeTable;
    @FXML
    private ComboBox<SymbolLocales> symbolLocalesBox;
    @FXML
    private TableView<LocaleProperty> symbolsTable;
    @FXML
    private TextField filterField;
    @FXML
    private ComboBox<Integer> digitsFilterBox;
    @FXML
    private Label countLabel;
    @FXML
    private TableView<Currency> allTable;
    @FXML
    private TableColumn<Currency, String> allCodeColumn;
    @FXML
    private TableColumn<Currency, String> allNumericColumn;
    @FXML
    private TableColumn<Currency, String> allDigitsColumn;
    @FXML
    private TableColumn<Currency, String> allNameColumn;
    @FXML
    private TableColumn<Currency, String> allSymbolColumn;

    /// Creates the controller.
    ///
    /// @param context the category context
    public CurrencyCategoryController(final CategoryContext context) {
        this.context = context;
        this.state = context.state();
        this.resources = context.resources();
        this.uiLocale = this.state.getUiLanguage().locale();
    }

    @Override
    public void dispose() {
        this.subscriptions.forEach(Subscription::unsubscribe);
        this.subscriptions.clear();
    }

    @FXML
    private void initialize() {
        this.formats = table(this.formatsTable, this.resources.getString("number.format"));
        this.localeCurrency = table(this.localeTable, this.resources.getString("common.property"));
        this.symbols = table(this.symbolsTable, this.resources.getString("currency.currency"));
        this.visualizeCheck.selectedProperty()
                .subscribe(selected -> this.tables.forEach(t -> t.setVisualizeSpecialCharacters(selected)));

        initFormats();
        this.localeCurrency.setRows(Currencies.localeCurrencyRows(this.uiLocale));
        initSymbols();
        initAll();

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
        this.formats.setLocales(locales);
        this.localeCurrency.setLocales(locales);
        updateSymbolLocales();
        // the symbols depend on the main locale
        this.allTable.refresh();
        this.all.restoreOrder();
    }

    // --- Formats -----------------------------------------------------------------------------

    private void initFormats() {
        this.amountBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.amountBox.getStyleClass().add("mono");
        this.amountSuggestions = SuggestionBox.install(this.amountBox, this.context, "currency.amount",
                AMOUNT_SUGGESTIONS, text -> {
                    try {
                        this.amount = NumberOptions.parseDecimal(text);
                        showError(this.amountError, null);
                        this.amountSuggestions.remember(text.strip());
                        updateFormats();
                    } catch (NumberFormatException _) {
                        showError(this.amountError, Messages.format(this.resources, "common.number.invalid", text));
                    }
                });
        this.amountSuggestions.setValue(DEFAULT_AMOUNT);

        final var codes = new ArrayList<String>();
        codes.add(FROM_LOCALE);
        this.currencies.forEach(currency -> codes.add(currency.getCurrencyCode()));
        this.currencyBox.getItems().setAll(codes);
        this.currencyBox.setConverter(readOnly(code -> code.isEmpty()
                ? this.resources.getString("currency.fromLocale")
                : code + " · " + Currency.getInstance(code).getDisplayName(this.uiLocale)));
        this.currencyBox.setValue(FROM_LOCALE);
        this.currencyBox.setOnAction(_ -> updateFormats());

        this.digitsBox.getItems().setAll(UNCHANGED_DIGITS, Currencies.CURRENCY_DIGITS, 0, 1, 2, 3, 4);
        this.digitsBox.setConverter(readOnly(digits -> switch (digits) {
            case UNCHANGED_DIGITS -> this.resources.getString("currency.digits.unchanged");
            case Currencies.CURRENCY_DIGITS -> this.resources.getString("currency.digits.currency");
            default -> String.valueOf(digits);
        }));
        this.digitsBox.setValue(UNCHANGED_DIGITS);
        this.digitsBox.setOnAction(_ -> updateFormats());
        updateFormats();
    }

    private void updateFormats() {
        if (this.digitsBox.getValue() == null || this.currencyBox.getValue() == null) {
            return;
        }
        final var code = this.currencyBox.getValue();
        final var currency = code.isEmpty() ? null : Currency.getInstance(code);
        final var digits = this.digitsBox.getValue() == UNCHANGED_DIGITS ? null : this.digitsBox.getValue();
        this.formats.setRows(Currencies.formatRows(this.amount, currency, digits));
    }

    // --- Symbols -----------------------------------------------------------------------------

    private void initSymbols() {
        this.symbolLocalesBox.getItems().setAll(SymbolLocales.values());
        this.symbolLocalesBox.setConverter(readOnly(choice -> this.resources.getString(switch (choice) {
            case COLUMNS -> "common.locales.columns";
            case ENGLISH -> "currency.symbols.english";
        })));
        this.symbolLocalesBox.setValue(SymbolLocales.COLUMNS);
        this.symbolLocalesBox.setOnAction(_ -> updateSymbolLocales());
        this.symbols.setRows(Currencies.symbolRows(Currencies.SYMBOL_CURRENCIES));
    }

    private void updateSymbolLocales() {
        this.symbols.setLocales(this.symbolLocalesBox.getValue() == SymbolLocales.ENGLISH
                ? Currencies.ENGLISH_VARIANTS
                : this.state.columnLocales());
    }

    // --- All currencies ----------------------------------------------------------------------

    private void initAll() {
        this.all = new FilterTable<>(this.allTable, this.currencies, this.filterField, this.countLabel, this.context);
        this.allCodeColumn.setCellValueFactory(
                features -> new ReadOnlyStringWrapper(features.getValue().getCurrencyCode()));
        this.allNumericColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                features.getValue().getNumericCodeAsString()));
        this.allDigitsColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                String.valueOf(features.getValue().getDefaultFractionDigits())));
        this.allNameColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                features.getValue().getDisplayName(this.uiLocale)));
        this.allNameColumn.setComparator(Collator.getInstance(this.uiLocale)::compare);
        this.allSymbolColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                features.getValue().getSymbol(this.state.getMainLocale())));
        this.all.onDoubleClick(this::useCurrency);

        this.digitsFilterBox.getItems().setAll(ALL_DIGITS, -1, 0, 2, 3, 4);
        this.digitsFilterBox.setConverter(readOnly(digits -> digits == ALL_DIGITS
                ? this.resources.getString("currency.all.digitsAll")
                : String.valueOf(digits)));
        this.digitsFilterBox.setValue(ALL_DIGITS);
        this.digitsFilterBox.setOnAction(_ -> updateFilter());
        this.filterField.textProperty().subscribe((_, _) -> updateFilter());
        updateFilter();
    }

    private void updateFilter() {
        final var query = this.all.query();
        Predicate<Currency> predicate = currency -> query.isEmpty()
                || currency.getCurrencyCode().toLowerCase(Locale.ROOT).contains(query)
                || currency.getDisplayName(this.uiLocale).toLowerCase(this.uiLocale).contains(query);
        final var digits = this.digitsFilterBox.getValue();
        if (digits != null && digits != ALL_DIGITS) {
            predicate = predicate.and(currency -> currency.getDefaultFractionDigits() == digits);
        }
        this.all.filter(predicate);
    }

    @FXML
    private void onUseCurrency() {
        final var currency = this.allTable.getSelectionModel().getSelectedItem();
        if (currency != null) {
            useCurrency(currency);
        }
    }

    private void useCurrency(final Currency currency) {
        // the currency box updates the formats itself
        this.currencyBox.setValue(currency.getCurrencyCode());
    }
}
