package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.showError;

import java.text.Collator;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Predicate;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.text.Fact;
import name.ulbricht.locale.explorer.text.LocaleProperty;
import name.ulbricht.locale.explorer.zone.TimeZones;

/// Controller of the "Time zones" category.
///
/// The zone at the top is preset with the toolbar zone and can be changed for this category
/// only.
public final class TimeZoneCategoryController implements CategoryController {

    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");
    private static final List<String> DEFAULT_WORLD_ZONES = List.of(
            "Europe/Berlin", "America/New_York", "America/St_Johns", "Asia/Kolkata", "Asia/Kathmandu",
            "Australia/Lord_Howe", "Pacific/Chatham", "Pacific/Kiritimati");

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final Locale uiLocale;
    private final List<Subscription> subscriptions = new ArrayList<>();
    private final List<ZoneId> worldZones;
    private final List<String> zoneIds = ZoneId.getAvailableZoneIds().stream().sorted().toList();

    private ZoneId zone;
    private int filterYear;
    private int zoneYear;
    private List<Suggestion> suggestions = List.of();
    private LocaleTable names;
    private LocaleTable world;
    private FactTable rules;
    private FactTable transitions;
    private FactTable resolution;
    private SuggestionBox localDateTimeSuggestions;
    private FilterTable<ZoneId> all;

    @FXML
    private ComboBox<String> zoneBox;
    @FXML
    private TableView<LocaleProperty> namesTable;
    @FXML
    private TableView<Fact> rulesTable;
    @FXML
    private TableView<Fact> transitionsTable;
    @FXML
    private ComboBox<String> addZoneBox;
    @FXML
    private TableView<LocaleProperty> worldTable;
    @FXML
    private ComboBox<String> localDateTimeBox;
    @FXML
    private Label gapError;
    @FXML
    private TableView<Fact> resolutionTable;
    @FXML
    private TextField filterField;
    @FXML
    private CheckBox unusualCheck;
    @FXML
    private CheckBox dstCheck;
    @FXML
    private CheckBox shortIdCheck;
    @FXML
    private Label countLabel;
    @FXML
    private TableView<ZoneId> allTable;
    @FXML
    private TableColumn<ZoneId, String> allIdColumn;
    @FXML
    private TableColumn<ZoneId, ZoneOffset> allOffsetColumn;
    @FXML
    private TableColumn<ZoneId, String> allNameColumn;
    @FXML
    private TableColumn<ZoneId, String> allDstColumn;
    @FXML
    private TableColumn<ZoneId, String> allShortIdColumn;

    /// Creates the controller.
    ///
    /// @param context the category context
    public TimeZoneCategoryController(final CategoryContext context) {
        this.context = context;
        this.state = context.state();
        this.resources = context.resources();
        this.uiLocale = this.state.getUiLanguage().locale();
        this.worldZones = new ArrayList<>(context.store().loadWorldZones(
                DEFAULT_WORLD_ZONES.stream().map(ZoneId::of).toList()));
    }

    @Override
    public void dispose() {
        this.subscriptions.forEach(Subscription::unsubscribe);
        this.subscriptions.clear();
    }

    @FXML
    private void initialize() {
        initTables();
        initZoneBoxes();
        initLocalDateTime();
        initAllZones();

        // The toolbar zone also moves the instant, so even the same zone needs new instant values.
        this.subscriptions.add(this.state.zoneProperty().subscribe(toolbarZone -> {
            if (toolbarZone.equals(this.zone)) {
                updateInstantDependent();
            } else {
                setZone(toolbarZone);
            }
        }));
        this.subscriptions.add(this.state.mainLocaleProperty().subscribe((_, _) -> updateLocales()));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(this::updateLocales));
        this.subscriptions.add(this.state.dateTimeProperty().subscribe((_, _) -> updateDateTimeDependent()));
        updateLocales();
    }

    private void initTables() {
        this.names = new LocaleTable(this.namesTable, this.resources.getString("zone.pattern"), this.context);
        this.world = new LocaleTable(this.worldTable, this.resources.getString("zone.world.zone"), this.context);
        final var property = this.resources.getString("common.property");
        final var value = this.resources.getString("common.value");
        this.rules = new FactTable(this.rulesTable, property, value, this.context);
        this.transitions = new FactTable(this.transitionsTable, this.resources.getString("zone.transition"), value,
                this.context);
        this.resolution = new FactTable(this.resolutionTable, property, value, this.context);
    }

    private void initZoneBoxes() {
        this.zoneBox.getItems().setAll(this.zoneIds);
        this.zoneBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        ChoiceHandler.install(this.zoneBox, text -> {
            try {
                setZone(ZoneId.of(text == null ? "" : text.strip()));
                this.zoneBox.pseudoClassStateChanged(ERROR, false);
            } catch (DateTimeException _) {
                this.zoneBox.pseudoClassStateChanged(ERROR, true);
            }
        });
        this.addZoneBox.getItems().setAll(this.zoneIds);
        this.addZoneBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
    }

    private void initLocalDateTime() {
        this.localDateTimeBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.localDateTimeBox.getStyleClass().add("mono");
        this.localDateTimeSuggestions = SuggestionBox.install(this.localDateTimeBox, this.context, "zone.localDateTime",
                List.of(), text -> {
                    if (updateResolution(text.strip())) {
                        this.localDateTimeSuggestions.remember(text.strip());
                    }
                });
    }

    private Instant instant() {
        return this.state.resolution().resolved().toInstant();
    }

    private void setZone(final ZoneId newZone) {
        // setting the zone box calls back with the same zone
        if (newZone.equals(this.zone)) {
            return;
        }
        this.zone = newZone;
        updateZoneDependent();
    }

    /// Shows a zone chosen with a button or a double click; the same zone is rebuilt too.
    private void showZone(final ZoneId chosenZone) {
        if (chosenZone.equals(this.zone)) {
            updateZoneDependent();
        } else {
            setZone(chosenZone);
        }
    }

    /// Rebuilds what depends on the zone and on the year of the toolbar instant: the names,
    /// the date-time checked for gaps and overlaps, and everything that depends on the instant.
    private void updateZoneDependent() {
        // also replaces an invalid text left in the zone box
        this.zoneBox.setValue(this.zone.getId());
        this.zoneBox.pseudoClassStateChanged(ERROR, false);
        this.zoneYear = this.state.getDateTime().getYear();
        this.names.setRows(TimeZones.nameRows(this.zone, this.zoneYear));
        updateInstantDependent();
        this.localDateTimeSuggestions.setValue(this.suggestions.getFirst().value());
    }

    /// Suggests local date-times in the next gaps and overlaps and the one of the toolbar.
    private void updateSuggestions() {
        final var current = new ArrayList<Suggestion>();
        for (final var example : TimeZones.examples(this.zone, instant())) {
            current.add(new Suggestion(example.dateTime().toString(),
                    example.gap() ? "suggest.zone.gap" : "suggest.zone.overlap"));
        }
        final var normal = this.state.getDateTime().truncatedTo(ChronoUnit.MINUTES).toString();
        current.add(new Suggestion(normal, "suggest.zone.toolbar"));
        // in live mode, most seconds change nothing
        if (!current.equals(this.suggestions)) {
            this.suggestions = current;
            this.localDateTimeSuggestions.setSuggestions(current);
        }
    }

    private void updateDateTimeDependent() {
        if (this.state.getDateTime().getYear() != this.zoneYear) {
            updateZoneDependent();
        } else {
            updateInstantDependent();
        }
    }

    private void updateInstantDependent() {
        this.rules.setFacts(TimeZones.ruleFacts(this.zone, instant()));
        this.transitions.setFacts(TimeZones.transitionFacts(this.zone, instant(), 6));
        this.world.setRows(TimeZones.worldClockRows(this.worldZones, instant()));
        updateSuggestions();
        // offsets in "All zones" depend on the instant, the filters on the instant and the year
        this.allTable.refresh();
        this.all.restoreOrder();
        if (this.state.getDateTime().getYear() != this.filterYear || this.unusualCheck.isSelected()) {
            updateFilter();
        }
    }

    private void updateLocales() {
        final var locales = this.state.columnLocales();
        this.names.setLocales(locales);
        this.world.setLocales(locales);
    }

    @FXML
    private void onUseToolbarZone() {
        showZone(this.state.getZone());
    }

    // --- World clock -------------------------------------------------------------------------

    @FXML
    private void onAddWorldZone() {
        try {
            addWorldZone(ZoneId.of(this.addZoneBox.getValue() == null ? "" : this.addZoneBox.getValue().strip()));
            this.addZoneBox.pseudoClassStateChanged(ERROR, false);
        } catch (DateTimeException _) {
            this.addZoneBox.pseudoClassStateChanged(ERROR, true);
        }
    }

    @FXML
    private void onRemoveWorldZone() {
        // only a selected row: the focus alone is set on the first row whenever rows are set
        final var selected = this.worldTable.getSelectionModel().getSelectedCells();
        final var row = selected.isEmpty() ? -1 : selected.getFirst().getRow();
        if (row >= 0 && row < this.worldZones.size()) {
            this.worldZones.remove(row);
            this.context.store().saveWorldZones(this.worldZones);
            updateInstantDependent();
        }
    }

    private void addWorldZone(final ZoneId zoneId) {
        if (!this.worldZones.contains(zoneId)) {
            this.worldZones.add(zoneId);
            this.context.store().saveWorldZones(this.worldZones);
            updateInstantDependent();
        }
    }

    // --- Gap and overlap ---------------------------------------------------------------------

    /// Shows how a local date-time is resolved, or the error.
    ///
    /// @return whether the text is a local date-time
    private boolean updateResolution(final String text) {
        try {
            final var dateTime = LocalDateTime.parse(text);
            this.resolution.setFacts(TimeZones.resolutionFacts(dateTime, this.zone));
            showError(this.gapError, null);
            return true;
        } catch (final DateTimeParseException e) {
            this.resolution.setFacts(List.of());
            showError(this.gapError, Messages.format(this.resources, "zone.gap.invalid", e.getMessage()));
            return false;
        }
    }

    // --- All zones ---------------------------------------------------------------------------

    private void initAllZones() {
        this.all = new FilterTable<>(this.allTable, this.zoneIds.stream().map(ZoneId::of).toList(), this.filterField,
                this.countLabel, this.context);
        this.allTable.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.allIdColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(features.getValue().getId()));
        this.allOffsetColumn.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(
                features.getValue().getRules().getOffset(instant())));
        this.allOffsetColumn.setComparator(Comparator.comparingInt(ZoneOffset::getTotalSeconds));
        this.allNameColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                TimeZones.displayName(features.getValue(), this.uiLocale)));
        this.allNameColumn.setComparator(Collator.getInstance(this.uiLocale)::compare);
        this.allDstColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                TimeZones.hasDaylightSaving(features.getValue(), this.state.getDateTime().getYear()) ? "✓" : ""));
        this.allShortIdColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                TimeZones.shortIds(features.getValue())));

        this.all.onDoubleClick(this::showZone);

        this.filterField.textProperty().subscribe((_, _) -> updateFilter());
        this.unusualCheck.selectedProperty().subscribe((_, _) -> updateFilter());
        this.dstCheck.selectedProperty().subscribe((_, _) -> updateFilter());
        this.shortIdCheck.selectedProperty().subscribe((_, _) -> updateFilter());
        updateFilter();
    }

    private void updateFilter() {
        final var query = this.all.query();
        final var now = instant();
        final var year = this.state.getDateTime().getYear();
        this.filterYear = year;
        Predicate<ZoneId> predicate = zoneId -> query.isEmpty()
                || zoneId.getId().toLowerCase(Locale.ROOT).contains(query)
                || TimeZones.displayName(zoneId, this.uiLocale).toLowerCase(this.uiLocale).contains(query);
        if (this.unusualCheck.isSelected()) {
            predicate = predicate.and(zoneId -> TimeZones.isUnusual(zoneId.getRules().getOffset(now)));
        }
        if (this.dstCheck.isSelected()) {
            predicate = predicate.and(zoneId -> TimeZones.hasDaylightSaving(zoneId, year));
        }
        if (this.shortIdCheck.isSelected()) {
            predicate = predicate.and(zoneId -> !TimeZones.shortIds(zoneId).isEmpty());
        }
        this.all.filter(predicate);
    }

    @FXML
    private void onAllUseZone() {
        final var selected = this.allTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showZone(selected);
        }
    }

    @FXML
    private void onAllAddWorld() {
        final var selected = this.allTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            addWorldZone(selected);
        }
    }
}
