package name.ulbricht.locale.explorer.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

/// Runs tests on the JavaFX application thread, with the headless platform of JavaFX: no window
/// opens and no display is needed.
public final class FxThread {

    static {
        System.setProperty("glass.platform", "Headless");
        System.setProperty("prism.order", "sw");
        Platform.startup(() -> {
            // nothing to show
        });
        Platform.setImplicitExit(false);
    }

    private FxThread() {
    }

    /// Runs an action and waits until it and everything it posted with `Platform.runLater` is done.
    ///
    /// Also fails for exceptions thrown by listeners and event handlers, which JavaFX only passes to
    /// the uncaught exception handler.
    public static void run(final Action action) throws Exception {
        final var uncaught = new ConcurrentLinkedQueue<Throwable>();
        call(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((_, e) -> uncaught.add(e));
            action.run();
            return null;
        });
        call(() -> null);
        if (!uncaught.isEmpty()) {
            throw new AssertionError("Exception in a listener or event handler", uncaught.peek());
        }
    }

    private static <T> T call(final Callable<T> callable) throws Exception {
        final var task = new FutureTask<>(callable);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);
    }

    /// An action that may throw.
    @FunctionalInterface
    public interface Action {

        void run() throws Exception;
    }
}
