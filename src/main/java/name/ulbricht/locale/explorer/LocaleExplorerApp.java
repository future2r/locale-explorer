package name.ulbricht.locale.explorer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.geometry.NodeOrientation;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.PreferencesStore;
import name.ulbricht.locale.explorer.ui.LiveClock;
import name.ulbricht.locale.explorer.ui.MainController;
import name.ulbricht.locale.explorer.ui.ThemeManager;

/// The JavaFX application of the Locale Explorer; [Main] launches it.
///
/// Builds the main window from FXML and rebuilds it whenever the UI language changes. The
/// [AppState] outlives these rebuilds.
public final class LocaleExplorerApp extends Application {

    private static final double WINDOW_WIDTH = 1100;
    private static final double WINDOW_HEIGHT = 720;

    private PreferencesStore store;
    private AppState state;
    private LiveClock liveClock;
    private Stage stage;
    private Scene scene;
    private ThemeManager themeManager;
    private MainController controller;

    /// Creates the application; JavaFX calls this before [#init()].
    public LocaleExplorerApp() {
        // all set-up happens in init() and start(Stage)
    }

    @Override
    public void init() {
        this.store = new PreferencesStore();
        this.state = new AppState(this.store.load());
        // the settings hold a local date-time; this also sets its offset, in case it occurs twice
        this.state.setNow(Instant.now());
    }

    @Override
    public void start(final Stage primaryStage) {
        this.stage = primaryStage;
        this.liveClock = new LiveClock(this.state);

        // On small or highly scaled screens, leave room for the title bar and the taskbar.
        final var screen = Screen.getPrimary().getVisualBounds();
        this.scene = new Scene(loadMainView(),
                Math.min(WINDOW_WIDTH, screen.getWidth() * 0.9), Math.min(WINDOW_HEIGHT, screen.getHeight() * 0.85));
        this.themeManager = new ThemeManager(this.scene, this.state);
        this.themeManager.apply();

        this.state.uiLanguageProperty().subscribe((_, _) -> rebuild());

        this.stage.setTitle(Messages.bundle(this.state.getUiLanguage()).getString("app.title"));
        AppIcons.apply(this.stage);
        this.stage.setScene(this.scene);
        this.stage.show();
    }

    @Override
    public void stop() {
        if (this.liveClock != null) {
            this.liveClock.stop();
        }
        this.store.save(this.state.toSettings());
    }

    private void rebuild() {
        this.scene.setRoot(loadMainView());
        this.themeManager.apply();
        this.stage.setTitle(Messages.bundle(this.state.getUiLanguage()).getString("app.title"));
    }

    private Parent loadMainView() {
        final var previous = this.controller;
        final var language = this.state.getUiLanguage();
        final var loader = new FXMLLoader(MainController.class.getResource("main.fxml"), Messages.bundle(language));
        loader.setControllerFactory(_ -> new MainController(this.state, this.store));
        try {
            final Parent root = loader.load();
            root.setNodeOrientation(language.isRightToLeft()
                    ? NodeOrientation.RIGHT_TO_LEFT
                    : NodeOrientation.LEFT_TO_RIGHT);
            this.controller = loader.getController();
            // release the old view only once the new one has loaded
            if (previous != null) {
                previous.dispose();
            }
            return root;
        } catch (final IOException e) {
            throw new UncheckedIOException("Could not load main view", e);
        }
    }
}
