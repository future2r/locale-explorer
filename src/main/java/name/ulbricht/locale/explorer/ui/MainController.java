package name.ulbricht.locale.explorer.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.zone.ZoneRulesProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.Subscription;
import javafx.util.converter.LocalDateStringConverter;

import name.ulbricht.locale.explorer.AppIcons;
import name.ulbricht.locale.explorer.export.TableExport;
import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.Category;
import name.ulbricht.locale.explorer.model.PreferencesStore;
import name.ulbricht.locale.explorer.model.Theme;
import name.ulbricht.locale.explorer.text.Locales;

/// Controller of the main window: settings, toolbar, category list, code panel and status bar.
///
/// A new instance is created whenever the UI language changes; [#dispose()] removes the
/// listeners this controller registered on the long-lived [AppState].
public final class MainController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");

    private final AppState state;
    private final PreferencesStore store;
    private final List<Subscription> subscriptions = new ArrayList<>();
    private CategoryController categoryController;
    private boolean updating;
    /// The time text last written into the time field by the program.
    private String shownTime = "";

    @FXML
    private ResourceBundle resources;
    @FXML
    private MenuButton settingsButton;
    @FXML
    private ComboBox<UiLanguage> languageBox;
    @FXML
    private ComboBox<Theme> themeBox;
    @FXML
    private Spinner<Integer> fontSizeSpinner;
    @FXML
    private ComboBox<Locale> mainLocaleBox;
    @FXML
    private HBox compareChips;
    @FXML
    private ComboBox<Locale> addCompareBox;
    @FXML
    private ComboBox<String> zoneBox;
    @FXML
    private DatePicker datePicker;
    @FXML
    private TextField timeField;
    @FXML
    private CheckBox liveCheck;
    @FXML
    private Label resolutionHint;
    @FXML
    private ListView<Category> categoryList;
    @FXML
    private StackPane categoryHost;
    @FXML
    private TextArea codeArea;
    @FXML
    private Label javaLabel;
    @FXML
    private Label javafxLabel;
    @FXML
    private Label tzdataLabel;
    @FXML
    private Label localesLabel;
    @FXML
    private Label statusMessage;

    /// Creates the controller.
    ///
    /// @param state the application state
    /// @param store the preferences store
    public MainController(final AppState state, final PreferencesStore store) {
        this.state = state;
        this.store = store;
    }

    /// Removes all listeners registered on the application state.
    public void dispose() {
        disposeCategory();
        this.subscriptions.forEach(Subscription::unsubscribe);
        this.subscriptions.clear();
    }

    @FXML
    private void initialize() {
        initSettings();
        initLocales();
        initZone();
        initDateTime();
        initCategories();
        initStatusBar();
        initAccessibleTexts();
    }

    /// Names the toolbar inputs for screen readers; their visible labels are separate nodes.
    private void initAccessibleTexts() {
        this.mainLocaleBox.setAccessibleText(this.resources.getString("toolbar.locale"));
        this.addCompareBox.setAccessibleText(this.resources.getString("toolbar.compare.add"));
        this.zoneBox.setAccessibleText(this.resources.getString("toolbar.zone"));
        this.datePicker.setAccessibleText(this.resources.getString("toolbar.instant"));
        this.timeField.setAccessibleText(this.resources.getString("toolbar.instant"));
    }

    private void initSettings() {
        this.languageBox.getItems().setAll(UiLanguage.values());
        this.languageBox.setConverter(Controls.readOnly(UiLanguage::nativeName));
        this.languageBox.setValue(this.state.getUiLanguage());
        ChoiceHandler.install(this.languageBox, language -> {
            if (language != null && language != this.state.getUiLanguage()) {
                this.settingsButton.hide();
                // The whole view is rebuilt, so let the current event finish first.
                Platform.runLater(() -> this.state.setUiLanguage(language));
            }
        });

        this.themeBox.getItems().setAll(Theme.values());
        this.themeBox.setConverter(Controls.readOnly(theme -> this.resources.getString(theme.messageKey())));
        this.themeBox.setValue(this.state.getTheme());
        ChoiceHandler.install(this.themeBox, theme -> {
            if (theme != null) {
                this.state.setTheme(theme);
            }
        });

        Controls.integerSpinner(this.fontSizeSpinner, AppState.MIN_FONT_SIZE, AppState.MAX_FONT_SIZE,
                this.state.getFontSize());
        this.fontSizeSpinner.valueProperty().subscribe(size -> {
            if (size != null) {
                this.state.setFontSize(size);
            }
        });
    }

    private void initLocales() {
        final var converter = new LocaleConverter(this.state.getUiLanguage().locale());

        this.mainLocaleBox.getItems().setAll(Locales.available());
        this.mainLocaleBox.setConverter(converter);
        this.mainLocaleBox.setValue(this.state.getMainLocale());
        ChoiceHandler.install(this.mainLocaleBox, locale -> {
            if (locale == null) {
                this.mainLocaleBox.setValue(this.state.getMainLocale());
            } else {
                this.state.setMainLocale(locale);
            }
        });
        // The main locale can also be changed in the Locale category.
        this.subscriptions.add(this.state.mainLocaleProperty().subscribe(locale -> {
            if (!locale.equals(this.mainLocaleBox.getValue())) {
                this.mainLocaleBox.setValue(locale);
            }
        }));

        this.addCompareBox.getItems().setAll(Locales.available());
        this.addCompareBox.setConverter(converter);
        ChoiceHandler.install(this.addCompareBox, locale -> {
            if (locale == null) {
                return;
            }
            final var compare = this.state.getCompareLocales();
            if (!compare.contains(locale) && !locale.equals(this.state.getMainLocale())) {
                compare.add(locale);
            }
            Platform.runLater(() -> this.addCompareBox.getSelectionModel().clearSelection());
        });

        this.subscriptions.add(this.state.getCompareLocales().subscribe(this::updateCompareChips));
        // Code shown for a column refers to its locale; after a locale change it may be gone.
        this.subscriptions.add(this.state.mainLocaleProperty().subscribe((_, _) -> showCode(null)));
        this.subscriptions.add(this.state.getCompareLocales().subscribe(() -> showCode(null)));
        updateCompareChips();
    }

    private void updateCompareChips() {
        final var displayLocale = this.state.getUiLanguage().locale();
        this.compareChips.getChildren().setAll(this.state.getCompareLocales().stream()
                .map(locale -> compareChip(locale, displayLocale))
                .toList());
    }

    private Node compareChip(final Locale locale, final Locale displayLocale) {
        final var chip = new Button(locale.toLanguageTag() + "  ✕");
        chip.getStyleClass().add("locale-chip");
        chip.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        final var removeText = Messages.format(this.resources, "toolbar.compare.remove",
                locale.getDisplayName(displayLocale));
        chip.setTooltip(Controls.tooltip(removeText));
        chip.setAccessibleText(removeText);
        chip.setOnAction(_ -> this.state.getCompareLocales().remove(locale));
        return chip;
    }

    private void initZone() {
        this.zoneBox.getItems().setAll(ZoneId.getAvailableZoneIds().stream().sorted().toList());
        this.zoneBox.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        ChoiceHandler.install(this.zoneBox, text -> {
            try {
                this.state.setZone(ZoneId.of(text == null ? "" : text.strip()));
                this.zoneBox.pseudoClassStateChanged(ERROR, false);
            } catch (DateTimeException _) {
                this.zoneBox.pseudoClassStateChanged(ERROR, true);
            }
        });
        this.subscriptions.add(this.state.zoneProperty().subscribe(zone -> this.zoneBox.setValue(zone.getId())));
        this.subscriptions.add(this.state.zoneProperty().subscribe((_, _) -> updateResolutionHint()));
    }

    private void initDateTime() {
        this.datePicker.setConverter(new LocalDateStringConverter(
                DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ISO_LOCAL_DATE));
        this.datePicker.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        // The calendar popup names months and weekdays in the default format locale.
        Controls.applyScriptFont(this.datePicker, DateTimeFormatter.ofPattern("LLLL ccc")
                .withLocale(Locale.getDefault(Locale.Category.FORMAT))
                .format(LocalDate.now()));
        this.datePicker.valueProperty().subscribe(date -> {
            if (!this.updating && date != null) {
                this.state.setDateTime(this.state.getDateTime().with(date));
            }
        });

        this.timeField.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        this.timeField.setOnAction(_ -> commitTime());
        this.timeField.focusedProperty().subscribe((_, focused) -> {
            // Only an edited time is taken over when leaving the field; otherwise, in live mode, the
            // time shown when the field got the focus would be written back.
            if (focused) {
                return;
            }
            if (this.timeField.getText().equals(this.shownTime)) {
                // back to the shown time: nothing to take over, but no error either
                this.timeField.pseudoClassStateChanged(ERROR, false);
                this.timeField.setTooltip(null);
            } else {
                commitTime();
            }
        });

        this.liveCheck.setSelected(this.state.isLive());
        this.liveCheck.selectedProperty().subscribe(this.state::setLive);

        this.subscriptions.add(this.state.dateTimeProperty().subscribe(this::showDateTime));
    }

    private void showDateTime(final LocalDateTime dateTime) {
        this.updating = true;
        try {
            this.datePicker.setValue(dateTime.toLocalDate());
            if (!this.timeField.isFocused()) {
                this.shownTime = dateTime.toLocalTime().format(TIME_FORMAT);
                this.timeField.setText(this.shownTime);
                this.timeField.pseudoClassStateChanged(ERROR, false);
                this.timeField.setTooltip(null);
            }
        } finally {
            this.updating = false;
        }
        updateResolutionHint();
    }

    private void commitTime() {
        try {
            // whole seconds, like "Now" and live mode; shown in the same format, also while the
            // field keeps the focus
            final var time = LocalTime.parse(this.timeField.getText().strip()).truncatedTo(ChronoUnit.SECONDS);
            this.shownTime = time.format(TIME_FORMAT);
            if (!this.timeField.getText().equals(this.shownTime)) {
                this.timeField.setText(this.shownTime);
                // setText puts the caret at the start; keep editing at the end
                this.timeField.end();
            }
            this.timeField.pseudoClassStateChanged(ERROR, false);
            this.timeField.setTooltip(null);
            final var date = this.state.getDateTime().toLocalDate();
            this.state.setDateTime(LocalDateTime.of(date, time));
        } catch (DateTimeParseException _) {
            this.timeField.pseudoClassStateChanged(ERROR, true);
            this.timeField.setTooltip(Controls.tooltip(this.resources.getString("toolbar.time.invalid")));
        }
    }

    @FXML
    private void onNow() {
        this.state.setDateTime(LocalDateTime.now(this.state.getZone()).truncatedTo(ChronoUnit.SECONDS));
    }

    private void updateResolutionHint() {
        final var resolution = this.state.resolution();
        final var text = switch (resolution.kind()) {
            case NORMAL -> "";
            case GAP -> Messages.format(this.resources, "hint.gap",
                    resolution.resolved().toLocalTime().format(TIME_FORMAT) + " (" + resolution.offset().getId() + ")");
            case OVERLAP -> Messages.format(this.resources, "hint.overlap", resolution.offset().getId());
        };
        this.resolutionHint.setText(text);
        this.resolutionHint.setVisible(!text.isEmpty());
        this.resolutionHint.setManaged(!text.isEmpty());
    }

    private void initCategories() {
        this.categoryList.getItems().setAll(Category.values());
        this.categoryList.setCellFactory(_ -> new ListCell<>() {
            @Override
            protected void updateItem(final Category category, final boolean empty) {
                super.updateItem(category, empty);
                setText(empty || category == null ? null
                        : MainController.this.resources.getString(category.messageKey()));
            }
        });
        this.categoryList.getSelectionModel().selectedItemProperty().subscribe(category -> {
            if (category != null) {
                this.state.setCategory(category);
                showCategory(category);
            }
        });
        this.categoryList.getSelectionModel().select(this.state.getCategory());
    }

    private void showCategory(final Category category) {
        disposeCategory();
        showCode(null);
        final var context = new CategoryContext(this.state, this.store, this.resources, this::showCode);
        final var view = CategoryViews.load(category, context);
        if (view.isPresent()) {
            this.categoryController = view.get().controller();
            this.categoryHost.getChildren().setAll(view.get().node());
            if (view.get().node().lookup(".category-tabs") instanceof TabPane tabs) {
                tabs.getSelectionModel().selectedItemProperty().subscribe((_, _) -> showCode(null));
            }
        } else {
            final var title = new Label(this.resources.getString(category.messageKey()));
            title.getStyleClass().add("category-title");
            final var text = new Label(this.resources.getString("category.placeholder"));
            text.setWrapText(true);
            final var placeholder = new VBox(title, text);
            placeholder.getStyleClass().add("category-placeholder");
            this.categoryHost.getChildren().setAll(placeholder);
        }
    }

    private void disposeCategory() {
        if (this.categoryController != null) {
            this.categoryController.dispose();
            this.categoryController = null;
        }
    }

    private void showCode(final String code) {
        // Java code is always left to right; the hint follows the UI language.
        final var text = code == null ? this.resources.getString("code.none") : code;
        if (text.equals(this.codeArea.getText())) {
            // keep the scroll position when the same code is sent again, as in live mode
            return;
        }
        this.codeArea.setNodeOrientation(code == null ? NodeOrientation.INHERIT : NodeOrientation.LEFT_TO_RIGHT);
        this.codeArea.setText(text);
    }

    private void initStatusBar() {
        this.javaLabel.setText(Messages.format(this.resources, "status.java", Runtime.version().toString()));
        this.javafxLabel.setText(Messages.format(this.resources, "status.javafx",
                System.getProperty("javafx.runtime.version", "?")));
        this.tzdataLabel.setText(Messages.format(this.resources, "status.tzdata",
                ZoneRulesProvider.getVersions("UTC").lastKey()));
        this.localesLabel.setText(Messages.format(this.resources, "status.locales", Locales.available().size()));
        for (final var label : List.of(this.javaLabel, this.javafxLabel, this.tzdataLabel)) {
            label.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        }
    }

    @FXML
    private void onAbout() {
        final var alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(this.resources.getString("about.title"));
        alert.setHeaderText(this.resources.getString("app.title"));
        alert.setContentText(String.join("\n", this.resources.getString("about.text"), "",
                this.javaLabel.getText(), this.javafxLabel.getText(), this.tzdataLabel.getText()));
        showDialog(alert);
    }

    /// Shows a dialog with the icon, theme, font size and text direction of the main window.
    private void showDialog(final Alert alert) {
        final var scene = this.categoryHost.getScene();
        alert.initOwner(scene.getWindow());
        final var pane = alert.getDialogPane();
        pane.getStylesheets().setAll(scene.getStylesheets());
        pane.setStyle(scene.getRoot().getStyle());
        pane.setNodeOrientation(scene.getRoot().getNodeOrientation());
        AppIcons.apply((Stage) pane.getScene().getWindow());
        alert.showAndWait();
    }

    // --- Export ------------------------------------------------------------------------------

    @FXML
    private void onCopyMarkdown() {
        exportTables().ifPresent(export -> {
            Controls.copyToClipboard(TableExport.markdown(export.title(), export.tables()));
            showStatus(this.resources.getString("export.copied"));
        });
    }

    @FXML
    private void onSaveMarkdown() {
        exportTables().ifPresent(export -> save(export, "md", "export.filter.markdown",
                TableExport.markdown(export.title(), export.tables())));
    }

    @FXML
    private void onSaveCsv() {
        exportTables().ifPresent(export -> save(export, "csv", "export.filter.csv",
                TableExport.BYTE_ORDER_MARK + TableExport.csv(export.tables())));
    }

    private record Export(String title, String fileName, List<TableExport.Table> tables) {
    }

    private java.util.Optional<Export> exportTables() {
        final var view = this.categoryHost.getChildren().isEmpty() ? null : this.categoryHost.getChildren().getFirst();
        final var result = view == null ? java.util.Optional.<VisibleTables.Result>empty() : VisibleTables.read(view);
        if (result.isEmpty()) {
            showStatus(this.resources.getString("export.noTable"));
            return java.util.Optional.empty();
        }
        final var category = this.resources.getString(this.state.getCategory().messageKey());
        final var tab = result.get().tabTitle();
        final var title = tab.isEmpty() ? category : category + " · " + tab;
        final var fileName = (this.state.getCategory().id() + (tab.isEmpty() ? "" : "-" + tab))
                .replaceAll("[^\\p{L}\\p{N}._-]+", "-").toLowerCase(Locale.ROOT);
        return java.util.Optional.of(new Export(title, fileName, result.get().tables()));
    }

    private void save(final Export export, final String extension, final String filterKey, final String content) {
        final var chooser = new FileChooser();
        chooser.setInitialFileName(export.fileName() + "." + extension);
        chooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter(this.resources.getString(filterKey), "*." + extension));
        final var file = chooser.showSaveDialog(this.categoryHost.getScene().getWindow());
        if (file == null) {
            return;
        }
        try {
            Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
            showStatus(Messages.format(this.resources, "export.saved", file.getName()));
        } catch (final IOException e) {
            showDialog(new Alert(Alert.AlertType.ERROR, Messages.format(this.resources, "export.failed",
                    e.getMessage())));
        }
    }

    private void showStatus(final String message) {
        this.statusMessage.setText(message);
        final var clear = new PauseTransition(Duration.seconds(6));
        clear.setOnFinished(_ -> {
            if (message.equals(this.statusMessage.getText())) {
                this.statusMessage.setText("");
            }
        });
        clear.play();
    }

    @FXML
    private void onExit() {
        Platform.exit();
    }

}
