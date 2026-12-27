package name.ulbricht.locale.explorer.ui;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;

/// What a user does with the controls of a view.
final class UserInput {

    private UserInput() {
    }

    /// Types a text into a combo box and presses Enter.
    static void enter(final ComboBox<?> box, final String text) {
        box.getEditor().setText(text);
        box.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
    }

    static <S> void focusCell(final TableView<S> table, final int row, final int column) {
        table.getFocusModel().focus(row, table.getColumns().get(column));
    }

    static <S> void selectCell(final TableView<S> table, final int row, final int column) {
        table.getSelectionModel().clearAndSelect(row, table.getColumns().get(column));
    }

    /// Selects the tab that contains the node with an `fx:id`.
    static void selectTabOf(final TabPane tabs, final String id) {
        tabs.getSelectionModel().select(tabs.getTabs().stream()
                .filter(tab -> Views.descendants(tab.getContent()).stream().anyMatch(node -> id.equals(node.getId())))
                .findFirst().orElseThrow());
    }

    /// Shows a node on the headless platform, so that it can have the focus.
    static void show(final Parent node) {
        showStage(new Scene(node, 1100, 720));
    }

    static void showStage(final Scene scene) {
        final var stage = new Stage();
        stage.setScene(scene);
        stage.show();
        stage.requestFocus();
    }

    /// Closes the window of a node.
    static void hide(final Node node) {
        node.getScene().getWindow().hide();
    }
}
