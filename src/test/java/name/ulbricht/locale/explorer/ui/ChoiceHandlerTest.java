package name.ulbricht.locale.explorer.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;

class ChoiceHandlerTest {

    @Test
    void browsingWithTheKeyboardIsNotAChoiceUntilEnter() throws Exception {
        FxThread.run(() -> {
            final var chosen = new ArrayList<String>();
            final var box = box(chosen);
            press(box, KeyCode.DOWN);
            box.setValue("b");
            box.setValue("c");
            assertEquals(List.of(), chosen);

            press(box, KeyCode.ENTER);
            assertEquals(List.of("c"), chosen);
            press(box, KeyCode.ENTER);
            assertEquals(List.of("c", "c"), chosen, "Enter evaluates an unchanged value again");
        });
    }

    @Test
    void valuesSetByTheProgramAreChosenOnce() throws Exception {
        FxThread.run(() -> {
            final var chosen = new ArrayList<String>();
            final var box = box(chosen);
            box.setValue("b");
            box.setValue("b");
            assertEquals(List.of("b"), chosen);
        });
    }

    @Test
    void leavingTheBoxAfterBrowsingRestoresTheChoice() throws Exception {
        FxThread.run(() -> {
            final var chosen = new ArrayList<String>();
            final var box = box(chosen);
            final var other = new TextField();
            final var stage = new Stage();
            stage.setScene(new Scene(new VBox(box, other)));
            stage.show();
            stage.requestFocus();
            box.requestFocus();
            press(box, KeyCode.DOWN);
            box.setValue("b");
            other.requestFocus();
            assertEquals("a", box.getValue());
            assertEquals(List.of(), chosen);
            stage.hide();
        });
    }

    private static ComboBox<String> box(final List<String> chosen) {
        final var box = new ComboBox<String>();
        box.getItems().setAll("a", "b", "c");
        box.setValue("a");
        ChoiceHandler.install(box, chosen::add);
        return box;
    }

    private static void press(final ComboBox<String> box, final KeyCode code) {
        box.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }
}
