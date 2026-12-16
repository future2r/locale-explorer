package name.ulbricht.locale.explorer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import java.time.LocalDate;

import javafx.geometry.NodeOrientation;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.DatePicker;
import javafx.scene.control.MenuButton;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;

import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.PreferencesStore;
import name.ulbricht.locale.explorer.ui.FxThread;

/// Runs the application on the headless platform, without opening a window.
class LocaleExplorerAppTest {

    private final LocaleExplorerApp app = new LocaleExplorerApp();
    private Stage stage;
    private Parent firstRoot;

    @Test
    void changingTheLanguageRebuildsTheViewAndIsStored() throws Exception {
        final var original = new PreferencesStore().load();
        try {
            FxThread.run(() -> {
                this.app.init();
                this.stage = new Stage();
                this.app.start(this.stage);
                this.firstRoot = this.stage.getScene().getRoot();
                assertEquals(LocalDate.now(), datePicker(this.firstRoot).getValue());
                languageBox(this.firstRoot).setValue(UiLanguage.ARABIC);
            });
            FxThread.run(() -> {
                final var root = this.stage.getScene().getRoot();
                assertNotSame(this.firstRoot, root);
                assertEquals(NodeOrientation.RIGHT_TO_LEFT, root.getNodeOrientation());
                assertEquals(UiLanguage.ARABIC, languageBox(root).getValue());

                // the old view no longer follows the state
                final var date = LocalDate.of(2000, 1, 1);
                datePicker(root).setValue(date);
                assertNotEquals(date, datePicker(this.firstRoot).getValue());
                this.stage.hide();
                this.app.stop();
            });
            assertEquals(UiLanguage.ARABIC, new PreferencesStore().load().uiLanguage());
        } finally {
            new PreferencesStore().save(original);
        }
    }

    private static DatePicker datePicker(final Parent root) {
        return (DatePicker) root.lookup("#datePicker");
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<UiLanguage> languageBox(final Parent root) {
        final var settings = (CustomMenuItem) ((MenuButton) root.lookup(".settings-button")).getItems().getFirst();
        return (ComboBox<UiLanguage>) settings.getContent().lookup("#languageBox");
    }
}
