package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.readOnly;
import static name.ulbricht.locale.explorer.ui.Controls.showError;
import static name.ulbricht.locale.explorer.ui.Controls.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.lists.TextFormats;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Controller of the "Lists, text" category.
public final class ListsCategoryController implements CategoryController {

    private static final String DEFAULT_ITEMS = "Äpfel | Birnen | Bananen";
    private static final String DEFAULT_MESSAGE =
            "{0} hat am {1,date,long} {2,choice,0#keine Dateien|1#eine Datei|1<{2,number,integer} Dateien} gelöscht.";
    private static final String DEFAULT_WORDS = "title | İSTANBUL | ıssız | Straße | ΟΔΟΣ | ǅemal";
    private static final String DEFAULT_FORMAT = "%1$,.2f € am %2$tA";
    private static final double FORMAT_VALUE = -1234567.891;
    private static final String FORMAT_TEXT = "title";
    private static final long FORMAT_NUMBER = 1234567;

    private static final List<Suggestion> ITEM_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_ITEMS, "suggest.list.fruit"),
            new Suggestion("Ana | Isabel", "suggest.list.spanishAnd"),
            new Suggestion("siete | ocho", "suggest.list.spanishOr"),
            new Suggestion("Hund", "suggest.list.single"),
            new Suggestion("A | B | C | D | E", "suggest.list.many"),
            new Suggestion("Rot, Grün | Blau", "suggest.list.comma"));

    private static final List<Suggestion> MESSAGE_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_MESSAGE, "suggest.message.choice"),
            new Suggestion("{0} deleted {2,choice,0#no files|1#one file|1<{2,number,integer} files} on {1,date,full}.",
                    "suggest.message.english"),
            new Suggestion("'{0}' bleibt stehen, ''{0}'' wird zu '{0}'", "suggest.message.quotes"),
            new Suggestion("{2,number,percent} · {2,number,#,##0.0} · {2,number,currency}", "suggest.message.numbers"),
            new Suggestion("{1,date,short} {1,time,short} · {1,time,full}", "suggest.message.timeZone"));

    private static final List<Suggestion> WORD_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_WORDS, "suggest.case.mixed"),
            new Suggestion("title | İstanbul | ıssız | kırmızı", "suggest.case.turkish"),
            new Suggestion("Straße | ﬂuss | ŉ", "suggest.case.expansion"),
            new Suggestion("ΟΔΟΣ | ΣΊΣΥΦΟΣ | όσος", "suggest.case.greek"),
            new Suggestion("i̇ | İ | Ĩ", "suggest.case.lithuanian"));

    private static final List<Suggestion> FORMAT_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_FORMAT, "suggest.format.mixed"),
            new Suggestion("%2$tA, %2$te. %2$tB %2$tY", "suggest.format.date"),
            new Suggestion("%4$,d Dateien", "suggest.format.grouping"),
            new Suggestion("%1$s", "suggest.format.toString"),
            new Suggestion("%3$S", "suggest.format.upper"),
            new Suggestion("%1$.0f · %1$.1f", "suggest.format.rounding"));

    private enum CaseLocales {
        FIXED, COLUMNS
    }

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final List<Subscription> subscriptions = new ArrayList<>();

    private LocaleTable lists;
    private LocaleTable messages;
    private LocaleTable cases;
    private LocaleTable formats;
    private SuggestionBox itemSuggestions;
    private SuggestionBox messageSuggestions;
    private SuggestionBox wordSuggestions;
    private SuggestionBox formatSuggestions;

    @FXML
    private ComboBox<String> itemsBox;
    @FXML
    private TableView<LocaleProperty> listTable;
    @FXML
    private ComboBox<String> messagePatternBox;
    @FXML
    private TextField nameField;
    @FXML
    private Label dateLabel;
    @FXML
    private Spinner<Integer> countSpinner;
    @FXML
    private Label messageError;
    @FXML
    private TableView<LocaleProperty> messageTable;
    @FXML
    private ComboBox<String> wordsBox;
    @FXML
    private ComboBox<CaseLocales> caseLocalesBox;
    @FXML
    private TableView<LocaleProperty> caseTable;
    @FXML
    private ComboBox<String> formatBox;
    @FXML
    private Label formatHint;
    @FXML
    private Label formatError;
    @FXML
    private TableView<LocaleProperty> formatTable;

    /// Creates the controller.
    ///
    /// @param context the category context
    public ListsCategoryController(final CategoryContext context) {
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
        this.lists = new LocaleTable(this.listTable, format, this.context);
        this.messages = new LocaleTable(this.messageTable, format, this.context);
        this.cases = new LocaleTable(this.caseTable, this.resources.getString("case.word"), this.context);
        this.formats = new LocaleTable(this.formatTable, this.resources.getString("format.pattern"), this.context);

        initLists();
        initMessages();
        initCases();
        initFormats();

        this.subscriptions.add(this.state.mainLocaleProperty().subscribe((_, _) -> updateLocales()));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(this::updateLocales));
        this.subscriptions.add(this.state.dateTimeProperty().subscribe((_, _) -> updateDateTimeDependent()));
        this.subscriptions.add(this.state.zoneProperty().subscribe((_, _) -> updateDateTimeDependent()));
        updateLocales();
    }

    private void updateLocales() {
        final var locales = this.state.columnLocales();
        this.lists.setLocales(locales);
        this.messages.setLocales(locales);
        this.formats.setLocales(locales);
        updateCaseLocales();
    }

    private void updateDateTimeDependent() {
        updateMessages();
        updateFormats();
    }

    // --- ListFormat --------------------------------------------------------------------------

    private void initLists() {
        this.itemSuggestions = SuggestionBox.install(this.itemsBox, this.context, "list.items",
                ITEM_SUGGESTIONS, value -> {
                    updateLists();
                    this.itemSuggestions.remember(value);
                });
        this.itemSuggestions.setValue(DEFAULT_ITEMS);
    }

    private void updateLists() {
        this.lists.setRows(TextFormats.listRows(TextFormats.items(text(this.itemsBox))));
    }

    // --- MessageFormat -----------------------------------------------------------------------

    private void initMessages() {
        this.messagePatternBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.messagePatternBox.getStyleClass().add("mono");
        this.messageSuggestions = SuggestionBox.install(this.messagePatternBox, this.context, "message.pattern",
                MESSAGE_SUGGESTIONS, value -> {
                    if (updateMessages()) {
                        this.messageSuggestions.remember(value);
                    }
                });
        this.messageSuggestions.setValue(DEFAULT_MESSAGE);
        Controls.integerSpinner(this.countSpinner, 0, Integer.MAX_VALUE, 1234);
        this.countSpinner.valueProperty().subscribe((_, _) -> updateMessages());
        this.nameField.setOnAction(_ -> updateMessages());
        this.nameField.focusedProperty().subscribe((_, focused) -> {
            if (!focused) {
                updateMessages();
            }
        });
        updateMessages();
    }

    /// Shows the messages for the pattern, or the error.
    ///
    /// @return whether the pattern is valid; `false` also while the inputs are not set up yet
    private boolean updateMessages() {
        if (this.countSpinner.getValueFactory() == null) {
            return false;
        }
        final var dateTime = this.state.resolution().resolved();
        this.dateLabel.setText(dateTime.toInstant().toString());
        try {
            this.messages.setRows(TextFormats.messageRows(text(this.messagePatternBox), this.nameField.getText(),
                    dateTime, this.countSpinner.getValue()));
            showError(this.messageError, null);
            return true;
        } catch (final IllegalArgumentException e) {
            this.messages.setRows(List.of());
            showError(this.messageError, Messages.format(this.resources, "message.invalid", e.getMessage()));
            return false;
        }
    }

    // --- Case mapping ------------------------------------------------------------------------

    private void initCases() {
        this.wordSuggestions = SuggestionBox.install(this.wordsBox, this.context, "case.words",
                WORD_SUGGESTIONS, value -> {
                    updateCases();
                    this.wordSuggestions.remember(value);
                });
        this.wordSuggestions.setValue(DEFAULT_WORDS);
        this.caseLocalesBox.getItems().setAll(CaseLocales.values());
        this.caseLocalesBox.setConverter(readOnly(value -> this.resources.getString(
                value == CaseLocales.FIXED ? "case.locales.fixed" : "common.locales.columns")));
        this.caseLocalesBox.setValue(CaseLocales.FIXED);
        this.caseLocalesBox.setOnAction(_ -> updateCaseLocales());
    }

    private void updateCases() {
        this.cases.setRows(TextFormats.caseRows(TextFormats.items(text(this.wordsBox))));
    }

    private void updateCaseLocales() {
        this.cases.setLocales(this.caseLocalesBox.getValue() == CaseLocales.COLUMNS
                ? this.state.columnLocales()
                : TextFormats.CASE_LOCALES);
    }

    // --- String.format -----------------------------------------------------------------------

    private void initFormats() {
        this.formatBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.formatBox.getStyleClass().add("mono");
        this.formatSuggestions = SuggestionBox.install(this.formatBox, this.context, "format.pattern",
                FORMAT_SUGGESTIONS, value -> {
                    if (updateFormats()) {
                        this.formatSuggestions.remember(value);
                    }
                });
        this.formatSuggestions.setValue(DEFAULT_FORMAT);
    }

    /// Shows the format rows, including the own format string if there is one.
    ///
    /// @return whether the own format string is valid
    private boolean updateFormats() {
        final var dateTime = this.state.resolution().resolved();
        this.formatHint.setText(Messages.format(this.resources, "format.hint",
                String.valueOf(FORMAT_VALUE), dateTime.toString(), FORMAT_TEXT, String.valueOf(FORMAT_NUMBER)));
        final var own = text(this.formatBox);
        final var error = own.isEmpty() ? Optional.<String>empty()
                : TextFormats.formatError(own, FORMAT_VALUE, dateTime, FORMAT_TEXT, FORMAT_NUMBER);
        showError(this.formatError,
                error.map(message -> Messages.format(this.resources, "format.invalid", message)).orElse(null));
        // an invalid own format string is not shown as a row; it might not even be formattable
        final var patterns = new ArrayList<String>();
        if (!own.isEmpty() && error.isEmpty()) {
            patterns.add(own);
        }
        TextFormats.FORMAT_PATTERNS.stream().filter(pattern -> !patterns.contains(pattern)).forEach(patterns::add);
        this.formats.setRows(TextFormats.formatRows(patterns, FORMAT_VALUE, dateTime, FORMAT_TEXT, FORMAT_NUMBER));
        return error.isEmpty();
    }
}
