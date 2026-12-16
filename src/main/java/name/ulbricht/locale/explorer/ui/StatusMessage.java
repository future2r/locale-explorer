package name.ulbricht.locale.explorer.ui;

import javafx.animation.PauseTransition;
import javafx.scene.control.Label;
import javafx.util.Duration;

/// A message in the status bar that disappears after a few seconds.
final class StatusMessage {

    /// How long a message is shown.
    static final Duration DURATION = Duration.seconds(6);

    private final Label label;
    private final PauseTransition pause = new PauseTransition(DURATION);

    /// Sets up the message.
    ///
    /// @param label the label showing it
    StatusMessage(final Label label) {
        this.label = label;
        this.pause.setOnFinished(_ -> label.setText(""));
    }

    /// Shows a message for the full duration, also if another one is still shown.
    ///
    /// @param message the message
    void show(final String message) {
        this.label.setText(message);
        this.pause.playFromStart();
    }

    /// Returns the timer that removes the message.
    ///
    /// @return the timer
    PauseTransition timer() {
        return this.pause;
    }
}
