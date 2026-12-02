package name.ulbricht.locale.explorer;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.Category;
import name.ulbricht.locale.explorer.model.PreferencesStore;
import name.ulbricht.locale.explorer.model.Settings;
import name.ulbricht.locale.explorer.model.Theme;
import name.ulbricht.locale.explorer.ui.MainController;
import name.ulbricht.locale.explorer.ui.ThemeManager;

/// Renders the picture at the top of `README.md` without opening a window:
/// `mvnw test -Dtest=ReadmeScreenshotTest -Dscreenshot=docs/screenshot.png`.
///
/// The picture shows the main window at its default size in the light theme, with fixed settings
/// (locales, time zone, date) so that it only changes when the user interface does.
@EnabledIfSystemProperty(named = "screenshot", matches = ".+")
class ReadmeScreenshotTest {

    private static final double WIDTH = 1100;
    private static final double HEIGHT = 720;

    /// The category shown: the same instant formatted for four locales side by side.
    private static final Category CATEGORY = Category.DATE_TIME;

    @Test
    void renderReadmeScreenshot() throws Exception {
        final var file = Path.of(System.getProperty("screenshot")).toAbsolutePath();
        Files.createDirectories(file.getParent());
        final var image = new CompletableFuture<WritableImage>();
        Platform.startup(() -> {
            try {
                image.complete(render());
            } catch (final Throwable t) {
                image.completeExceptionally(t);
            }
        });
        write(image.get(60, TimeUnit.SECONDS), file);
    }

    private static WritableImage render() throws Exception {
        final var settings = new Settings(UiLanguage.ENGLISH, Theme.LIGHT, 13, Locale.GERMANY,
                List.of(Locale.US, Locale.JAPAN, Locale.forLanguageTag("ar-EG")), ZoneId.of("Europe/Berlin"),
                LocalDateTime.of(2026, 12, 24, 18, 30), CATEGORY);
        final var state = new AppState(settings);
        final var store = new PreferencesStore();
        final var loader = new FXMLLoader(MainController.class.getResource("main.fxml"),
                Messages.bundle(state.getUiLanguage()));
        loader.setControllerFactory(_ -> new MainController(state, store));
        final Parent root = loader.load();
        final var scene = new Scene(root, WIDTH, HEIGHT);
        new ThemeManager(scene, state).apply();
        root.applyCss();
        root.layout();
        final var snapshot = scene.snapshot(null);
        ((MainController) loader.getController()).dispose();
        return snapshot;
    }

    private static void write(final WritableImage image, final Path file) throws Exception {
        final var width = (int) image.getWidth();
        final var height = (int) image.getHeight();
        final var buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        final var reader = image.getPixelReader();
        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                buffered.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        ImageIO.write(buffered, "png", file.toFile());
    }
}
