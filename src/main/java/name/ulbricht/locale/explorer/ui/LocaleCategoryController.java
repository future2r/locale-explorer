package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.readOnly;
import static name.ulbricht.locale.explorer.ui.Controls.showError;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.IllformedLocaleException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Locale.FilteringMode;
import java.util.Locale.LanguageRange;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.locale.LocaleDetails;
import name.ulbricht.locale.explorer.locale.LocaleExtensions;
import name.ulbricht.locale.explorer.locale.LocaleMatching;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.text.JavaCode;
import name.ulbricht.locale.explorer.text.LocaleProperty;
import name.ulbricht.locale.explorer.text.Locales;
import name.ulbricht.locale.explorer.text.TextDirection;

/// Controller of the "Locale" category with the tabs details, extensions, matching and all
/// locales.
public final class LocaleCategoryController implements CategoryController {

    private static final int EXTENSION_COLUMNS = 4;
    private static final int MAX_FILTER_RESULTS_SHOWN = 30;
    private static final String PRIORITY_LIST_FIELD = "locale.priorityList";
    private static final String DEFAULT_PRIORITY_LIST = "fr-CH, fr;q=0.9, en;q=0.8, de;q=0.7";
    private static final String DEFAULT_CUSTOM_CANDIDATES = "de-DE, de-AT, de-CH, fr-FR, fr-CH, en-US, en-GB";

    private static final List<Suggestion> PRIORITY_LIST_SUGGESTIONS = List.of(
            new Suggestion("de-CH, de;q=0.9, en;q=0.8", "suggest.match.swiss"),
            new Suggestion(DEFAULT_PRIORITY_LIST, "suggest.match.fr"),
            new Suggestion("*", "suggest.match.any"),
            new Suggestion("zh-Hant-TW, zh;q=0.8, en;q=0.5", "suggest.match.zh"),
            new Suggestion("en;q=0.1, ja;q=0.9", "suggest.match.weights"),
            new Suggestion("iw, ji, in", "suggest.match.legacy"),
            new Suggestion("de-*-DE", "suggest.match.extended"));

    /// The sets of candidate locales for matching.
    private enum Candidates {
        ALL, UI_LANGUAGES, CUSTOM
    }

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final Locale uiLocale;
    private final List<Subscription> subscriptions = new ArrayList<>();
    private final Map<String, ComboBox<String>> extensionBoxes = new LinkedHashMap<>();

    private LocaleTable details;
    private LocaleTable preview;
    private Locale extended;
    private SuggestionBox prioritySuggestions;
    private FilterTable<Locale> all;
    private boolean resettingExtensions;

    @FXML
    private TableView<LocaleProperty> detailsTable;

    @FXML
    private Label extBaseLabel;
    @FXML
    private GridPane extGrid;
    @FXML
    private Label extResultLabel;
    @FXML
    private Label extErrorLabel;
    @FXML
    private TableView<LocaleProperty> extPreviewTable;

    @FXML
    private ComboBox<String> priorityBox;
    @FXML
    private ComboBox<FilteringMode> modeBox;
    @FXML
    private ComboBox<Candidates> candidatesBox;
    @FXML
    private Label customCandidatesLabel;
    @FXML
    private TextField customCandidatesField;
    @FXML
    private Label matchErrorLabel;
    @FXML
    private TableView<LanguageRange> rangesTable;
    @FXML
    private TableColumn<LanguageRange, String> rangeColumn;
    @FXML
    private TableColumn<LanguageRange, String> weightColumn;
    @FXML
    private Label lookupLabel;
    @FXML
    private Label filterLabel;

    @FXML
    private TextField filterField;
    @FXML
    private CheckBox withRegionCheck;
    @FXML
    private CheckBox rtlOnlyCheck;
    @FXML
    private Label countLabel;
    @FXML
    private TableView<Locale> allTable;
    @FXML
    private TableColumn<Locale, String> allTagColumn;
    @FXML
    private TableColumn<Locale, String> allNameUiColumn;
    @FXML
    private TableColumn<Locale, Locale> allNameOwnColumn;
    @FXML
    private TableColumn<Locale, String> allDirectionColumn;

    /// Creates the controller.
    ///
    /// @param context the category context
    public LocaleCategoryController(final CategoryContext context) {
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
        initDetails();
        initExtensions();
        initMatching();
        initAllLocales();
    }

    // --- Details -----------------------------------------------------------------------------

    private void initDetails() {
        this.details = new LocaleTable(this.detailsTable, this.resources.getString("common.property"), this.context);
        this.details.setRows(LocaleDetails.rows(this.uiLocale));
        this.subscriptions.add(this.state.mainLocaleProperty().subscribe(
                _ -> this.details.setLocales(this.state.columnLocales())));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(
                () -> this.details.setLocales(this.state.columnLocales())));
    }

    // --- Extensions --------------------------------------------------------------------------

    private void initExtensions() {
        this.preview = new LocaleTable(this.extPreviewTable, this.resources.getString("locale.ext.example"),
                this.context);
        var index = 0;
        for (final var key : LocaleExtensions.KEYS) {
            final var box = new ComboBox<String>();
            box.setEditable(true);
            box.setMaxWidth(Double.MAX_VALUE);
            box.setVisibleRowCount(15);
            box.getStyleClass().add("mono");
            box.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
            box.getItems().add("");
            box.getItems().addAll(LocaleExtensions.suggestedValues(key));
            ChoiceHandler.install(box, _ -> updateExtensions());
            this.extensionBoxes.put(key, box);

            final var label = new Label(this.resources.getString("locale.ext." + key) + "  (" + key + ")");
            label.getStyleClass().add("field-label");
            final var field = new VBox(label, box);
            field.getStyleClass().add("tool-field");
            this.extGrid.add(field, index % EXTENSION_COLUMNS, index / EXTENSION_COLUMNS);
            index++;
        }
        this.subscriptions.add(this.state.mainLocaleProperty().subscribe(this::resetExtensions));
        this.subscriptions.add(this.state.dateTimeProperty().subscribe((_, _) -> updatePreviewRows()));
        this.subscriptions.add(this.state.zoneProperty().subscribe((_, _) -> updatePreviewRows()));
    }

    private void resetExtensions(final Locale base) {
        this.extBaseLabel.setText(base.toLanguageTag());
        // evaluate once at the end, not once per box
        this.resettingExtensions = true;
        try {
            this.extensionBoxes.forEach((key, box) -> {
                final var type = base.getUnicodeLocaleType(key);
                box.setValue(Objects.requireNonNullElse(type, ""));
            });
        } finally {
            this.resettingExtensions = false;
        }
        updateExtensions();
    }

    private void updateExtensions() {
        if (this.resettingExtensions) {
            return;
        }
        final var base = this.state.getMainLocale();
        final var keywords = new LinkedHashMap<String, String>();
        // the value, not the editor text: the editor is updated only after the value changed
        this.extensionBoxes.forEach((key, box) -> keywords.put(key, Objects.requireNonNullElse(box.getValue(), "")));
        try {
            this.extended = LocaleExtensions.apply(base, keywords);
            this.extResultLabel.setText(this.extended.toLanguageTag());
            showError(this.extErrorLabel, null);
            this.preview.setLocales(this.extended.equals(base) ? List.of(base) : List.of(base, this.extended));
        } catch (final IllformedLocaleException e) {
            this.extended = null;
            this.extResultLabel.setText("");
            showError(this.extErrorLabel, Messages.format(this.resources, "locale.ext.invalid", e.getMessage()));
            this.preview.setLocales(List.of(base));
        }
        updatePreviewRows();
    }

    private void updatePreviewRows() {
        this.preview.setRows(LocaleExtensions.previewRows(zonedDateTime()));
    }

    private ZonedDateTime zonedDateTime() {
        return this.state.resolution().resolved();
    }

    @FXML
    private void onExtUseMain() {
        if (this.extended != null) {
            this.state.setMainLocale(this.extended);
        }
    }

    @FXML
    private void onExtAddCompare() {
        addCompare(this.extended);
    }

    // --- Matching ----------------------------------------------------------------------------

    private void initMatching() {
        this.priorityBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.priorityBox.getStyleClass().add("mono");
        this.prioritySuggestions = SuggestionBox.install(this.priorityBox, this.context, PRIORITY_LIST_FIELD,
                PRIORITY_LIST_SUGGESTIONS, _ -> {
                    final var user = this.prioritySuggestions.isUserCommit();
                    runMatch(user, user);
                });

        this.modeBox.getItems().setAll(FilteringMode.values());
        this.modeBox.setValue(FilteringMode.AUTOSELECT_FILTERING);
        this.modeBox.setOnAction(_ -> runMatch(true, false));

        this.candidatesBox.getItems().setAll(Candidates.values());
        this.candidatesBox.setConverter(readOnly(candidates -> switch (candidates) {
            case ALL -> Messages.format(this.resources, "locale.match.candidates.all", Locales.available().size());
            case UI_LANGUAGES -> Messages.format(this.resources, "locale.match.candidates.ui",
                    UiLanguage.values().length);
            case CUSTOM -> this.resources.getString("locale.match.candidates.custom");
        }));
        this.candidatesBox.setValue(Candidates.ALL);
        this.candidatesBox.setOnAction(_ -> {
            updateCustomCandidatesVisibility();
            runMatch(true, false);
        });

        this.customCandidatesField.setText(DEFAULT_CUSTOM_CANDIDATES);
        this.customCandidatesField.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.customCandidatesField.setOnAction(_ -> runMatch(true, false));
        updateCustomCandidatesVisibility();

        this.rangeColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(features.getValue().getRange()));
        this.weightColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                String.valueOf(features.getValue().getWeight())));
        this.rangesTable.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);

        this.prioritySuggestions.setValue(DEFAULT_PRIORITY_LIST);
    }

    private void updateCustomCandidatesVisibility() {
        final var custom = this.candidatesBox.getValue() == Candidates.CUSTOM;
        for (final var node : List.of(this.customCandidatesLabel, this.customCandidatesField)) {
            node.setVisible(custom);
            node.setManaged(custom);
        }
    }

    private Collection<Locale> candidates() {
        return switch (this.candidatesBox.getValue()) {
            case ALL -> Locales.available();
            case UI_LANGUAGES -> Arrays.stream(UiLanguage.values()).map(UiLanguage::locale).toList();
            case CUSTOM -> Locales.parseTags(this.customCandidatesField.getText());
        };
    }

    /// Matches the priority list against the candidates.
    ///
    /// @param showCode whether to show the matching code (the user changed something)
    /// @param remember whether to add the priority list to its history (the user entered it)
    private void runMatch(final boolean showCode, final boolean remember) {
        // The value is updated on Enter and on selection; the editor text is only a fallback.
        final var text = this.priorityBox.getValue() != null ? this.priorityBox.getValue()
                : this.priorityBox.getEditor().getText();
        final var mode = this.modeBox.getValue();
        try {
            final var result = LocaleMatching.match(text, candidates(), mode);
            this.rangesTable.getItems().setAll(result.ranges());
            this.lookupLabel.setText(result.lookup().map(Locale::toLanguageTag)
                    .orElseGet(() -> this.resources.getString("locale.match.noMatch")));
            final var tags = result.filtered().stream()
                    .limit(MAX_FILTER_RESULTS_SHOWN)
                    .map(Locale::toLanguageTag)
                    .collect(Collectors.joining(", "));
            final var more = result.filtered().size() > MAX_FILTER_RESULTS_SHOWN ? ", …" : "";
            this.filterLabel.setText(result.filtered().isEmpty()
                    ? this.resources.getString("locale.match.noMatch")
                    : tags + more + "  ("
                            + Messages.format(this.resources, "locale.match.matches", result.filtered().size()) + ")");
            showError(this.matchErrorLabel, null);
            if (remember) {
                this.prioritySuggestions.remember(text);
            }
        } catch (final IllegalArgumentException e) {
            this.rangesTable.getItems().clear();
            this.lookupLabel.setText("");
            this.filterLabel.setText("");
            showError(this.matchErrorLabel, Messages.format(this.resources, "locale.match.invalid", e.getMessage()));
        }
        if (showCode) {
            this.context.codeSink().accept(matchingCode(text, mode));
        }
    }

    private String matchingCode(final String priorityList, final FilteringMode mode) {
        final var candidates = switch (this.candidatesBox.getValue()) {
            case ALL -> "Arrays.asList(Locale.getAvailableLocales())";
            case UI_LANGUAGES -> Arrays.stream(UiLanguage.values())
                    .map(language -> JavaCode.locale(language.locale()))
                    .collect(Collectors.joining(", ", "List.of(", ")"));
            case CUSTOM -> Locales.parseTags(this.customCandidatesField.getText()).stream()
                    .map(JavaCode::locale)
                    .collect(Collectors.joining(", ", "List.of(", ")"));
        };
        return String.join("\n",
                "var ranges = Locale.LanguageRange.parse(" + JavaCode.string(priorityList) + ");",
                "var candidates = " + candidates + ";",
                "Locale.lookup(ranges, candidates);",
                "Locale.filter(ranges, candidates, Locale.FilteringMode." + mode.name() + ");");
    }

    // --- All locales -------------------------------------------------------------------------

    private void initAllLocales() {
        this.all = new FilterTable<>(this.allTable, Locales.available(), this.filterField, this.countLabel,
                this.context);

        this.allTagColumn.setCellValueFactory(
                features -> new ReadOnlyStringWrapper(features.getValue().toLanguageTag()));
        this.allNameUiColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                features.getValue().getDisplayName(this.uiLocale)));
        this.allNameOwnColumn.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue()));
        this.allNameOwnColumn.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(final Locale locale, final boolean empty) {
                super.updateItem(locale, empty);
                if (empty || locale == null) {
                    setText(null);
                    Controls.applyScriptFont(this, null);
                    return;
                }
                setNodeOrientation(TextDirection.isRightToLeft(locale)
                        ? NodeOrientation.RIGHT_TO_LEFT
                        : NodeOrientation.LEFT_TO_RIGHT);
                setText(locale.getDisplayName(locale));
                Controls.applyScriptFont(this, getText());
            }
        });
        this.allNameOwnColumn.setComparator((a, b) -> a.getDisplayName(a).compareTo(b.getDisplayName(b)));
        this.allDirectionColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                TextDirection.isRightToLeft(features.getValue()) ? "RTL" : "LTR"));
        this.allTagColumn.setStyle("-fx-alignment: center-left;");

        this.all.onDoubleClick(this.state::setMainLocale);
        this.allTable.getSelectionModel().selectedItemProperty().subscribe(locale -> {
            if (locale != null) {
                this.context.codeSink().accept(JavaCode.withLocale(locale,
                        "locale.getDisplayName(" + JavaCode.locale(this.uiLocale) + ");",
                        "locale.getDisplayName(locale);"));
            }
        });

        this.filterField.textProperty().subscribe((_, _) -> updateFilter());
        this.withRegionCheck.selectedProperty().subscribe((_, _) -> updateFilter());
        this.rtlOnlyCheck.selectedProperty().subscribe((_, _) -> updateFilter());
        updateFilter();
    }

    private void updateFilter() {
        final var query = this.all.query();
        Predicate<Locale> predicate = locale -> query.isEmpty()
                || locale.toLanguageTag().toLowerCase(Locale.ROOT).contains(query)
                || locale.getDisplayName(this.uiLocale).toLowerCase(this.uiLocale).contains(query)
                || locale.getDisplayName(locale).toLowerCase(locale).contains(query);
        if (this.withRegionCheck.isSelected()) {
            predicate = predicate.and(locale -> !locale.getCountry().isEmpty());
        }
        if (this.rtlOnlyCheck.isSelected()) {
            predicate = predicate.and(TextDirection::isRightToLeft);
        }
        this.all.filter(predicate);
    }

    @FXML
    private void onAllUseMain() {
        final var locale = this.allTable.getSelectionModel().getSelectedItem();
        if (locale != null) {
            this.state.setMainLocale(locale);
        }
    }

    @FXML
    private void onAllAddCompare() {
        addCompare(this.allTable.getSelectionModel().getSelectedItem());
    }

    // --- Helpers -----------------------------------------------------------------------------

    private void addCompare(final Locale locale) {
        if (locale != null && !locale.equals(this.state.getMainLocale())
                && !this.state.getCompareLocales().contains(locale)) {
            this.state.getCompareLocales().add(locale);
        }
    }
}
