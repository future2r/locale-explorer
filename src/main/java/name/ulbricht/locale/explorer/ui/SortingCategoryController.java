package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.readOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.stream.Stream;

import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.lists.TextFormats;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.sorting.TextCollation;
import name.ulbricht.locale.explorer.text.Fact;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Controller of the "Sorting" category.
public final class SortingCategoryController implements CategoryController {

    private static final String DEFAULT_WORDS =
            "Zebra | Äpfel | apfel | Apfel | Ahorn | Österreich | Ozean | résumé | resume | Resume | Ñandu | "
                    + "Nadel | chata | cena | ıssız | Istanbul";
    private static final String DEFAULT_BOUNDARY_TEXT =
            "Dr. Müller kam um 9.30 Uhr. Er brachte éin Bild 👨‍👩‍👧 mit 🇩🇪-Fahne! Schön?";
    private static final String DEFAULT_NORMALIZATION_TEXT = "é · é · ﬁ · Å · Å · ① · ｶ · ㎏";

    private static final List<Locale> BOUNDARY_LOCALES = Stream.of("de-DE", "en-US", "th-TH", "ja-JP")
            .map(Locale::forLanguageTag).toList();

    private static final List<Suggestion> WORD_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_WORDS, "suggest.sort.mixed"),
            new Suggestion("Müller | Mueller | Muller | Mülheim | Mulde", "suggest.sort.umlauts"),
            new Suggestion("ångström | zebra | ärlig | öde | apa", "suggest.sort.swedish"),
            new Suggestion("chata | cena | hrad | dům | zámek", "suggest.sort.czech"),
            new Suggestion("côte | cote | coté | côté", "suggest.sort.french"),
            new Suggestion("item10 | item2 | item1 | Item3", "suggest.sort.numbers"));

    private static final List<Suggestion> BOUNDARY_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_BOUNDARY_TEXT, "suggest.boundary.mixed"),
            new Suggestion("ภาษาไทยไม่มีช่องว่างระหว่างคำ ประโยคที่สองครับ", "suggest.boundary.thai"),
            new Suggestion("日本語の文章です。二つ目の文。", "suggest.boundary.japanese"),
            new Suggestion("z.B. bzw. ca. 3 km. Ende.", "suggest.boundary.abbreviations"),
            new Suggestion("नमस्ते दुनिया", "suggest.boundary.devanagari"));

    private static final List<Suggestion> NORMALIZATION_SUGGESTIONS = List.of(
            new Suggestion(DEFAULT_NORMALIZATION_TEXT, "suggest.normalization.mixed"),
            new Suggestion("Å · Å · Å", "suggest.normalization.angstrom"),
            new Suggestion("ﬀ ﬁ ﬂ ﬃ ﬄ", "suggest.normalization.ligatures"),
            new Suggestion("한국어", "suggest.normalization.hangul"),
            new Suggestion("x² · ½ · Ⅻ", "suggest.normalization.compatibility"));

    private enum LocaleChoice {
        FIXED, COLUMNS
    }

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final List<Subscription> subscriptions = new ArrayList<>();

    private LocaleTable sorted;
    private LocaleTable compared;
    private FactTable plain;
    private LocaleTable boundaries;
    private FactTable normalization;
    private SuggestionBox wordSuggestions;
    private SuggestionBox boundarySuggestions;
    private SuggestionBox normalizationSuggestions;

    @FXML
    private ComboBox<String> wordsBox;
    @FXML
    private ComboBox<TextCollation.Strength> strengthBox;
    @FXML
    private ComboBox<TextCollation.Decomposition> decompositionBox;
    @FXML
    private ComboBox<LocaleChoice> sortLocalesBox;
    @FXML
    private TableView<LocaleProperty> sortTable;
    @FXML
    private TextField firstField;
    @FXML
    private TextField secondField;
    @FXML
    private TableView<LocaleProperty> compareTable;
    @FXML
    private TableView<Fact> plainTable;
    @FXML
    private ComboBox<String> boundaryTextBox;
    @FXML
    private ComboBox<LocaleChoice> boundaryLocalesBox;
    @FXML
    private TableView<LocaleProperty> boundaryTable;
    @FXML
    private ComboBox<String> normalizationBox;
    @FXML
    private TableView<Fact> normalizationTable;

    /// Creates the controller.
    ///
    /// @param context the category context
    public SortingCategoryController(final CategoryContext context) {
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
        this.sorted = new LocaleTable(this.sortTable, this.resources.getString("sort.codePointOrder"), this.context);
        this.compared = new LocaleTable(this.compareTable, this.resources.getString("sort.strength"), this.context);
        this.plain = new FactTable(this.plainTable, this.resources.getString("common.method"),
                this.resources.getString("common.value"), this.context);
        this.boundaries = new LocaleTable(this.boundaryTable, this.resources.getString("sort.boundary"), this.context);
        this.normalization = new FactTable(this.normalizationTable, this.resources.getString("sort.form"),
                this.resources.getString("common.value"), this.context);

        initSorting();
        initComparing();
        initBoundaries();
        initNormalization();

        this.subscriptions.add(this.state.mainLocaleProperty().subscribe((_, _) -> updateLocales()));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(this::updateLocales));
        updateLocales();
    }

    private void updateLocales() {
        this.compared.setLocales(this.state.columnLocales());
        this.boundaries.setLocales(this.boundaryLocalesBox.getValue() == LocaleChoice.COLUMNS
                ? this.state.columnLocales()
                : BOUNDARY_LOCALES);
        updateSorting();
    }

    private static String text(final ComboBox<String> box) {
        return Objects.requireNonNullElse(box.getValue(), "");
    }

    // --- Sorting -----------------------------------------------------------------------------

    private void initSorting() {
        this.strengthBox.getItems().setAll(TextCollation.STRENGTHS);
        this.strengthBox.setConverter(readOnly(TextCollation.Strength::name));
        this.strengthBox.setValue(TextCollation.STRENGTHS.get(2));
        this.strengthBox.setOnAction(_ -> updateSorting());
        this.decompositionBox.getItems().setAll(TextCollation.DECOMPOSITIONS);
        this.decompositionBox.setConverter(readOnly(TextCollation.Decomposition::name));
        this.decompositionBox.setValue(TextCollation.DECOMPOSITIONS.get(1));
        this.decompositionBox.setOnAction(_ -> {
            updateSorting();
            updateComparing();
        });
        this.sortLocalesBox.getItems().setAll(LocaleChoice.values());
        this.sortLocalesBox.setConverter(readOnly(choice -> choice == LocaleChoice.FIXED
                ? TextCollation.SORT_LOCALES.stream().map(Locale::toLanguageTag)
                        .reduce((a, b) -> a + ", " + b).orElse("")
                : this.resources.getString("common.locales.columns")));
        this.sortLocalesBox.setValue(LocaleChoice.FIXED);
        this.sortLocalesBox.setOnAction(_ -> updateSorting());

        this.wordSuggestions = SuggestionBox.install(this.wordsBox, this.context, "sort.words",
                WORD_SUGGESTIONS, value -> {
                    updateSorting();
                    this.wordSuggestions.remember(value);
                });
        // updateLocales() at the end of initialize() evaluates the words
        this.wordSuggestions.show(DEFAULT_WORDS);
    }

    private void updateSorting() {
        if (this.sortLocalesBox.getValue() == null || this.strengthBox.getValue() == null
                || this.decompositionBox.getValue() == null) {
            return;
        }
        final var locales = this.sortLocalesBox.getValue() == LocaleChoice.COLUMNS
                ? this.state.columnLocales()
                : TextCollation.SORT_LOCALES;
        this.sorted.setLocales(locales);
        this.sorted.setRows(TextCollation.sortRows(TextFormats.items(text(this.wordsBox)), this.strengthBox.getValue(),
                this.decompositionBox.getValue(), locales.getFirst()));
    }

    // --- Comparing ---------------------------------------------------------------------------

    private void initComparing() {
        for (final var field : List.of(this.firstField, this.secondField)) {
            field.textProperty().subscribe((_, _) -> updateComparing());
        }
        updateComparing();
    }

    private void updateComparing() {
        if (this.decompositionBox.getValue() == null) {
            return;
        }
        this.compared.setRows(TextCollation.compareRows(this.firstField.getText(), this.secondField.getText(),
                this.decompositionBox.getValue()));
        this.plain.setFacts(TextCollation.plainComparisons(this.firstField.getText(), this.secondField.getText()));
    }

    // --- Boundaries --------------------------------------------------------------------------

    private void initBoundaries() {
        this.boundaryLocalesBox.getItems().setAll(LocaleChoice.values());
        this.boundaryLocalesBox.setConverter(readOnly(choice -> choice == LocaleChoice.FIXED
                ? BOUNDARY_LOCALES.stream().map(Locale::toLanguageTag).reduce((a, b) -> a + ", " + b).orElse("")
                : this.resources.getString("common.locales.columns")));
        this.boundaryLocalesBox.setValue(LocaleChoice.FIXED);
        this.boundaryLocalesBox.setOnAction(_ -> updateLocales());

        this.boundarySuggestions = SuggestionBox.install(this.boundaryTextBox, this.context, "sort.boundaryText",
                BOUNDARY_SUGGESTIONS, value -> {
                    this.boundaries.setRows(TextCollation.boundaryRows(value));
                    this.boundarySuggestions.remember(value);
                });
        this.boundarySuggestions.setValue(DEFAULT_BOUNDARY_TEXT);
    }

    // --- Normalization -----------------------------------------------------------------------

    private void initNormalization() {
        this.normalizationSuggestions = SuggestionBox.install(this.normalizationBox, this.context, "sort.normalization",
                NORMALIZATION_SUGGESTIONS, value -> {
                    this.normalization.setFacts(TextCollation.normalizationFacts(value));
                    this.normalizationSuggestions.remember(value);
                });
        this.normalizationSuggestions.setValue(DEFAULT_NORMALIZATION_TEXT);
    }
}
