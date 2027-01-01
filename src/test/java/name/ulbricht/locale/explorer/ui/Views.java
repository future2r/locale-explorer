package name.ulbricht.locale.explorer.ui;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.prefs.Preferences;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Pane;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.Category;
import name.ulbricht.locale.explorer.model.PreferencesStore;
import name.ulbricht.locale.explorer.model.Settings;
import name.ulbricht.locale.explorer.model.Theme;

/// Loads views for tests and finds nodes in them.
final class Views {

    private Views() {
    }

    static AppState state(final UiLanguage language, final Category category) {
        return new AppState(new Settings(language, Theme.LIGHT, 13, Locale.GERMANY,
                List.of(Locale.US, Locale.forLanguageTag("ar-EG")), ZoneId.of("Europe/Berlin"),
                LocalDateTime.of(2026, 11, 24, 14, 35, 7), category));
    }

    static PreferencesStore store() {
        return new PreferencesStore(Preferences.userRoot().node("name/ulbricht/locale-explorer-views-test"));
    }

    static CategoryContext context(final AppState state, final TextArea codeArea) {
        return new CategoryContext(state, store(), Messages.bundle(state.getUiLanguage()),
                new CodePanel(codeArea, "no code"));
    }

    static CategoryViews.View load(final AppState state) {
        return load(state, new TextArea());
    }

    static CategoryViews.View load(final AppState state, final TextArea codeArea) {
        return CategoryViews.load(state.getCategory(), context(state, codeArea));
    }

    /// Loads the main window.
    static FXMLLoader loadMain(final AppState state) throws Exception {
        final var loader = new FXMLLoader(MainController.class.getResource("main.fxml"),
                Messages.bundle(state.getUiLanguage()));
        loader.setControllerFactory(_ -> new MainController(state, store()));
        final Parent root = loader.load();
        final var scene = new Scene(root, 1100, 720);
        new ThemeManager(scene, state).apply();
        root.applyCss();
        root.layout();
        return loader;
    }

    /// All nodes of a view, also those in tabs and scroll panes that have no skin yet.
    static List<Node> descendants(final Node node) {
        final var nodes = new ArrayList<Node>();
        nodes.add(node);
        switch (node) {
            case TabPane tabs -> tabs.getTabs().forEach(tab -> nodes.addAll(descendants(tab.getContent())));
            case ScrollPane pane -> nodes.addAll(descendants(pane.getContent()));
            case Pane pane -> pane.getChildren().forEach(child -> nodes.addAll(descendants(child)));
            default -> {
                // a control without children
            }
        }
        return nodes;
    }

    /// The node with an `fx:id`.
    static <N extends Node> N node(final Node root, final String id, final Class<N> type) {
        return descendants(root).stream().filter(node -> id.equals(node.getId())).map(type::cast)
                .findFirst().orElseThrow();
    }

    static List<TableView<?>> tables(final Node root) {
        final var tables = new ArrayList<TableView<?>>();
        for (final var node : descendants(root)) {
            if (node instanceof final TableView<?> table) {
                tables.add(table);
            }
        }
        return tables;
    }

    static TableView<?> table(final Node root, final String id) {
        return node(root, id, TableView.class);
    }

    /// Sorts a table by a column, like a click on its header.
    static <S> void sort(final TableView<S> table, final String columnId) {
        table.getSortOrder().add(table.getColumns().stream().filter(column -> columnId.equals(column.getId()))
                .findFirst().orElseThrow());
    }

    /// The values of a column from top to bottom.
    static List<Object> cells(final TableView<?> table, final String columnId) {
        final var column = table.getColumns().stream().filter(c -> columnId.equals(c.getId()))
                .findFirst().orElseThrow();
        final var cells = new ArrayList<Object>();
        for (var row = 0; row < table.getItems().size(); row++) {
            cells.add(column.getCellData(row));
        }
        return cells;
    }
}
