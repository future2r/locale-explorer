package name.ulbricht.locale.explorer.ui;

import static name.ulbricht.locale.explorer.ui.TestView.withCategory;
import static name.ulbricht.locale.explorer.ui.UserInput.hide;
import static name.ulbricht.locale.explorer.ui.UserInput.show;
import static name.ulbricht.locale.explorer.ui.Views.context;
import static name.ulbricht.locale.explorer.ui.Views.state;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;

import org.junit.jupiter.api.Test;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.i18n.UiLanguage;
import name.ulbricht.locale.explorer.model.Category;
import name.ulbricht.locale.explorer.model.Theme;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Checks single parts of the user interface, without opening a window.
class UiComponentTest {

    @Test
    void themeAndFontSizeAreApplied() throws Exception {
        final var defaultLocale = Locale.getDefault();
        // Arabic digits are not valid in a style sheet
        Locale.setDefault(Locale.forLanguageTag("ar-EG"));
        try {
            FxThread.run(() -> {
                final var state = state(UiLanguage.ENGLISH, Category.SYSTEM);
                final var scene = new Scene(new VBox());
                new ThemeManager(scene, state).apply();
                assertFalse(scene.getStylesheets().stream().anyMatch(sheet -> sheet.contains("dark")));
                state.setTheme(Theme.DARK);
                assertTrue(scene.getStylesheets().stream().anyMatch(sheet -> sheet.contains("dark")));
                state.setFontSize(20);
                assertEquals("-fx-font-size: 20px;", scene.getRoot().getStyle());
            });
        } finally {
            Locale.setDefault(defaultLocale);
        }
    }

    @Test
    void liveClockSetsTheCurrentTimeAtOnce() throws Exception {
        FxThread.run(() -> {
            final var state = state(UiLanguage.ENGLISH, Category.SYSTEM);
            final var clock = new LiveClock(state);
            assertEquals(LocalTime.of(14, 35, 7), state.getDateTime().toLocalTime());
            state.setLive(true);
            final var age = Duration.between(state.resolution().resolved().toInstant(), Instant.now());
            assertTrue(age.compareTo(Duration.ofMinutes(1)) < 0, age.toString());
            clock.stop();
        });
    }

    @Test
    void statusMessageIsShownForTheFullDurationAgain() throws Exception {
        FxThread.run(() -> {
            final var label = new Label();
            final var status = new StatusMessage(label);
            status.show("copied");
            status.timer().jumpTo(StatusMessage.DURATION.subtract(javafx.util.Duration.seconds(1)));
            status.show("copied");
            assertEquals(javafx.util.Duration.ZERO, status.timer().getCurrentTime());
            assertEquals("copied", label.getText());
            status.timer().getOnFinished().handle(null);
            assertEquals("", label.getText());
            status.timer().stop();
        });
    }

    @Test
    void errorDialogUsesTheUiLanguageOnly() throws Exception {
        FxThread.run(() -> {
            final var alert = Controls.errorAlert(Messages.bundle(UiLanguage.ENGLISH), "Failed");
            assertEquals("Locale Explorer", alert.getTitle());
            assertNull(alert.getHeaderText());
            assertEquals("Failed", alert.getContentText());
        });
    }

    @Test
    void exportReadsTheTablesOfTheSelectedTab() throws Exception {
        withCategory(Category.TIME_ZONES, view -> {
            view.show();
            final var tabs = (TabPane) view.root().lookup(".category-tabs");
            tabs.getSelectionModel().selectLast();
            view.root().getScene().getRoot().applyCss();
            view.root().getScene().getRoot().layout();
            final var result = VisibleTables.read(view.root()).orElseThrow();
            assertEquals(tabs.getTabs().getLast().getText(), result.tabTitle());
            assertEquals(1, result.tables().size());
            final var table = result.tables().getFirst();
            assertEquals(5, table.headers().size());
            assertTrue(table.rows().stream().anyMatch(row -> row.getFirst().equals("Europe/Berlin")
                    && row.get(1).equals("+01:00")), () -> table.rows().toString());
        });
    }

    @Test
    void cellsHaveTheDirectionOfTheirText() throws Exception {
        FxThread.run(() -> {
            final var tableView = new TableView<LocaleProperty>();
            final var table = new LocaleTable(tableView, "label",
                    context(state(UiLanguage.ENGLISH, Category.SYSTEM), new TextArea()));
            table.setLocales(List.of(Locale.forLanguageTag("sd-IN"), Locale.forLanguageTag("pa-PK")));
            table.setRows(List.of(LocaleProperty.literal("name", locale -> locale.getDisplayName(locale), _ -> "")));
            show(new VBox(tableView));
            tableView.applyCss();
            tableView.layout();
            final var orientations = tableView.lookupAll(".table-cell").stream().map(TableCell.class::cast)
                    .filter(c -> c.getTableColumn() != null && c.getTableColumn().getUserData() != null && !c.isEmpty())
                    .collect(Collectors.toMap(c -> c.getTableColumn().getText(), Node::getNodeOrientation));
            assertEquals(Map.of("sd-IN", NodeOrientation.RIGHT_TO_LEFT, "pa-PK", NodeOrientation.LEFT_TO_RIGHT),
                    orientations);
            hide(tableView);
        });
    }

    @Test
    void specialCharactersAreMarkedInPlace() throws Exception {
        FxThread.run(() -> {
            final var flow = MarkedText.of("\u22121\u00A0234\u200E");
            assertEquals(List.of("mark-minus-sign", "mark-space", "mark-no-break-space", "mark-bar",
                            "mark-direction-mark"),
                    flow.getChildren().stream().flatMap(n -> n.getStyleClass().stream())
                            .filter(name -> name.startsWith("mark-")).toList());
        });
    }
}
