package name.ulbricht.locale.explorer.ui;

import java.util.function.Function;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;

import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.Category;

/// A loaded view that a test uses like a user: the main window or a single category.
///
/// @param state the state the view shows
/// @param root the root node of the view
/// @param finder finds a node by its `fx:id`
/// @param codeArea the text area of the code panel
record TestView(AppState state, Parent root, Function<String, Node> finder, TextArea codeArea) {

    /// Runs an action with the English view of a category on the JavaFX application thread.
    static void withCategory(final Category category, final Action action) throws Exception {
        withCategory(Views.state(UiLanguage.ENGLISH, category), action);
    }

    /// Runs an action with the view of the category in a state on the JavaFX application thread.
    static void withCategory(final AppState state, final Action action) throws Exception {
        FxThread.run(() -> {
            final var codeArea = new TextArea();
            final var view = Views.load(state, codeArea);
            final var root = (Parent) view.node();
            run(new TestView(state, root, id -> Views.node(root, id, Node.class), codeArea), action,
                    view.controller()::dispose);
        });
    }

    /// Runs an action with the English main window on the JavaFX application thread.
    static void withMainWindow(final Category category, final Action action) throws Exception {
        FxThread.run(() -> {
            final var state = Views.state(UiLanguage.ENGLISH, category);
            final var loader = Views.loadMain(state);
            final Parent root = loader.getRoot();
            final MainController controller = loader.getController();
            run(new TestView(state, root, id -> root.lookup("#" + id), (TextArea) root.lookup("#codeArea")), action,
                    controller::dispose);
        });
    }

    private static void run(final TestView view, final Action action, final Runnable dispose) throws Exception {
        try {
            action.run(view);
        } finally {
            if (view.root.getScene() != null && view.root.getScene().getWindow() != null) {
                UserInput.hide(view.root);
            }
            dispose.run();
        }
    }

    <N extends Node> N node(final String id, final Class<N> type) {
        return type.cast(this.finder.apply(id));
    }

    @SuppressWarnings("unchecked")
    <T> ComboBox<T> box(final String id) {
        return node(id, ComboBox.class);
    }

    Label label(final String id) {
        return node(id, Label.class);
    }

    TableView<?> table(final String id) {
        return node(id, TableView.class);
    }

    String code() {
        return this.codeArea.getText();
    }

    /// Presses the button with a text.
    void press(final String text) {
        Views.descendants(this.root).stream()
                .filter(node -> node instanceof final Button button && text.equals(button.getText()))
                .map(Button.class::cast).findFirst().orElseThrow().fire();
    }

    /// Selects the tab that contains the node with an `fx:id`.
    void selectTabOf(final String id) {
        UserInput.selectTabOf((TabPane) Views.descendants(this.root).stream().filter(TabPane.class::isInstance)
                .findFirst().orElseThrow(), id);
    }

    /// Shows the view of a category on the headless platform, so that its nodes can have the focus.
    void show() {
        UserInput.show(this.root);
    }

    /// Something a test does with a view.
    @FunctionalInterface
    interface Action {

        void run(TestView view) throws Exception;
    }
}
