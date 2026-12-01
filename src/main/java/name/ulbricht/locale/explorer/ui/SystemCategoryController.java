package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.Controls.readOnly;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.TimeZone;

import javafx.application.ColorScheme;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.util.Subscription;

import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.system.SystemInfo;
import name.ulbricht.locale.explorer.system.SystemInfo.Experiment;
import name.ulbricht.locale.explorer.text.Fact;
import name.ulbricht.locale.explorer.text.Locales;

/// Controller of the "System" category.
public final class SystemCategoryController implements CategoryController {

    private static final PseudoClass DIFFERS = PseudoClass.getPseudoClass("differs");

    private enum Scope {
        ALL, DISPLAY, FORMAT
    }

    private final CategoryContext context;
    private final AppState state;
    private final ResourceBundle resources;
    private final List<Subscription> subscriptions = new ArrayList<>();

    private FactTable runtime;
    private FactTable defaults;
    private FactTable availability;

    @FXML
    private Label copyStatus;
    @FXML
    private Tab runtimeTab;
    @FXML
    private Tab defaultsTab;
    @FXML
    private Tab availabilityTab;
    @FXML
    private TableView<Fact> runtimeTable;
    @FXML
    private TableView<Fact> defaultsTable;
    @FXML
    private TableView<Fact> availabilityTable;
    @FXML
    private ComboBox<Locale> defaultLocaleBox;
    @FXML
    private ComboBox<Scope> scopeBox;
    @FXML
    private ComboBox<String> defaultZoneBox;
    @FXML
    private TableView<Experiment> experimentTable;
    @FXML
    private TableColumn<Experiment, String> callColumn;
    @FXML
    private TableColumn<Experiment, String> originalColumn;
    @FXML
    private TableColumn<Experiment, String> currentColumn;

    /// Creates the controller.
    ///
    /// @param context the category context
    public SystemCategoryController(final CategoryContext context) {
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
        final var property = this.resources.getString("common.property");
        final var value = this.resources.getString("common.value");
        this.runtime = new FactTable(this.runtimeTable, property, value, this.context);
        this.defaults = new FactTable(this.defaultsTable, property, value, this.context);
        this.availability = new FactTable(this.availabilityTable, this.resources.getString("common.method"), value,
                this.context);

        this.runtime.setFacts(SystemInfo.runtimeFacts());
        updateDefaults();
        this.subscriptions.add(this.state.mainLocaleProperty()
                .subscribe(locale -> this.availability.setFacts(SystemInfo.availabilityFacts(locale))));
        initChange();
    }

    private void updateDefaults() {
        final var facts = new ArrayList<>(SystemInfo.defaultFacts());
        facts.add(Fact.of("system.uiLanguage", this.state.getUiLanguage().tag(), "// setting of this application"));
        facts.add(Fact.of("system.colorScheme",
                Platform.getPreferences().getColorScheme() == ColorScheme.DARK ? "DARK" : "LIGHT",
                "Platform.getPreferences().getColorScheme();"));
        this.defaults.setFacts(facts);
    }

    // --- Changing the defaults ---------------------------------------------------------------

    private void initChange() {
        final var converter = new LocaleConverter(this.state.getUiLanguage().locale());
        this.defaultLocaleBox.getItems().setAll(Locales.available());
        this.defaultLocaleBox.setConverter(converter);
        this.defaultLocaleBox.setValue(Locale.getDefault());

        this.scopeBox.getItems().setAll(Scope.values());
        this.scopeBox.setConverter(readOnly(scope -> scope == Scope.ALL
                ? this.resources.getString("system.change.all")
                : scope.name()));
        this.scopeBox.setValue(Scope.ALL);

        this.defaultZoneBox.getItems().setAll(ZoneId.getAvailableZoneIds().stream().sorted().toList());
        this.defaultZoneBox.setValue(TimeZone.getDefault().getID());
        this.defaultZoneBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);

        this.experimentTable.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.experimentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        this.callColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(features.getValue().call()));
        this.originalColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(
                SystemInfo.originalValue(features.getValue())));
        this.currentColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(features.getValue().evaluate()));
        this.currentColumn.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(final String item, final boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                Controls.applyScriptFont(this, empty ? null : item);
                final var row = empty || getTableRow() == null ? null : getTableRow().getItem();
                pseudoClassStateChanged(DIFFERS, row != null && !SystemInfo.originalValue(row).equals(item));
            }
        });
        this.experimentTable.getSelectionModel().selectedItemProperty().subscribe(experiment -> {
            if (experiment != null) {
                this.context.codeSink().accept(experiment.call()
                        + ";\n// depends on Locale.getDefault() and TimeZone.getDefault()");
            }
        });
        this.experimentTable.getItems().setAll(SystemInfo.EXPERIMENTS);
    }

    @FXML
    private void onApplyDefaults() {
        final var locale = this.defaultLocaleBox.getValue();
        if (locale != null) {
            switch (this.scopeBox.getValue()) {
                case ALL -> Locale.setDefault(locale);
                case DISPLAY -> Locale.setDefault(Locale.Category.DISPLAY, locale);
                case FORMAT -> Locale.setDefault(Locale.Category.FORMAT, locale);
                default -> throw new IllegalStateException("Unknown scope: " + this.scopeBox.getValue());
            }
        }
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(this.defaultZoneBox.getValue())));
        } catch (RuntimeException _) {
            // keep the previous time zone for an invalid ID
        }
        refreshExperiments();
    }

    @FXML
    private void onResetDefaults() {
        SystemInfo.ORIGINAL.apply();
        this.defaultLocaleBox.setValue(Locale.getDefault());
        this.defaultZoneBox.setValue(TimeZone.getDefault().getID());
        refreshExperiments();
    }

    private void refreshExperiments() {
        this.experimentTable.refresh();
        updateDefaults();
    }

    // --- Markdown ----------------------------------------------------------------------------

    @FXML
    private void onCopyMarkdown() {
        final var markdown = new StringBuilder("# ").append(this.resources.getString("app.title")).append("\n");
        appendSection(markdown, this.runtimeTab.getText(), this.runtimeTable.getItems());
        appendSection(markdown, this.defaultsTab.getText(), this.defaultsTable.getItems());
        appendSection(markdown, this.availabilityTab.getText(), this.availabilityTable.getItems());
        Controls.copyToClipboard(markdown.toString());
        this.copyStatus.setText(this.resources.getString("system.copied"));
    }

    private void appendSection(final StringBuilder markdown, final String title, final List<Fact> facts) {
        markdown.append("\n## ").append(title).append("\n\n");
        markdown.append("| ").append(this.resources.getString("common.property")).append(" | ")
                .append(this.resources.getString("common.value")).append(" |\n|---|---|\n");
        for (final var fact : facts) {
            final var label = FactTable.label(fact, this.resources);
            final var value = FactTable.value(fact, this.resources);
            markdown.append("| ").append(escape(label)).append(" | ").append(escape(value)).append(" |\n");
        }
    }

    private static String escape(final String text) {
        return text.replace("|", "\\|").replace("\n", " ");
    }
}
