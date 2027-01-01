package name.ulbricht.locale.explorer.ui;

import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Function;

import javafx.application.Platform;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.Pane;
import javafx.scene.text.Font;
import javafx.util.StringConverter;

import name.ulbricht.locale.explorer.text.ScriptFonts;
import name.ulbricht.locale.explorer.text.TextDirection;

/// Small helpers shared by the controllers.
final class Controls {

    private static final ScriptFonts SCRIPT_FONTS = ScriptFonts.forOperatingSystem(System.getProperty("os.name"));

    private static Set<String> installedFamilies;

    private Controls() {
    }

    /// Copies a text to the system clipboard; empty texts are ignored.
    ///
    /// @param text the text, may be `null`
    static void copyToClipboard(final String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        final var content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }

    /// Returns the text of an editable combo box.
    ///
    /// @param box the combo box
    /// @return the text, empty if there is none
    static String text(final ComboBox<String> box) {
        return Objects.requireNonNullElse(box.getValue(), "");
    }

    /// Returns the orientation for a node that shows a text formatted for a locale.
    ///
    /// @param text   the text, may be `null`
    /// @param locale the locale
    /// @return the orientation
    static NodeOrientation orientation(final String text, final Locale locale) {
        return TextDirection.isRightToLeft(text, locale)
                ? NodeOrientation.RIGHT_TO_LEFT
                : NodeOrientation.LEFT_TO_RIGHT;
    }

    /// Creates a dialog with an error message, with the application name as title.
    ///
    /// The default title and header of an alert would be in the default language of the JVM.
    ///
    /// @param resources the messages of the UI language
    /// @param message   the message
    /// @return the dialog
    static Alert errorAlert(final ResourceBundle resources, final String message) {
        final var alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setTitle(resources.getString("app.title"));
        alert.setHeaderText(null);
        return alert;
    }

    /// Shows an error message below an input, or hides the label if there is none.
    ///
    /// @param label   the error label
    /// @param message the message, or `null` to hide the label
    static void showError(final Label label, final String message) {
        final var visible = message != null;
        label.setText(visible ? message : "");
        label.setVisible(visible);
        label.setManaged(visible);
    }

    /// Names the input fields below a node for screen readers.
    ///
    /// The label directly before an input field in the same container becomes its label; a field
    /// without a label is named by its prompt text. Works before the skins of tab and scroll panes
    /// exist.
    ///
    /// @param node the root node of a view
    static void nameInputs(final Node node) {
        switch (node) {
            case TabPane tabs -> tabs.getTabs().forEach(tab -> nameInputs(tab.getContent()));
            case ScrollPane scrollPane -> nameInputs(scrollPane.getContent());
            case Pane pane -> {
                Node previous = null;
                for (final var child : pane.getChildren()) {
                    if (isInput(child)) {
                        nameInput(child, previous);
                    } else {
                        nameInputs(child);
                    }
                    previous = child;
                }
            }
            default -> {
                // other nodes contain no input fields
            }
        }
    }

    private static boolean isInput(final Node node) {
        return node instanceof TextInputControl || node instanceof ComboBoxBase<?> || node instanceof Spinner<?>;
    }

    private static void nameInput(final Node input, final Node previous) {
        if (previous instanceof final Label label) {
            label.setLabelFor(input);
        } else if (input instanceof final TextInputControl field) {
            field.setAccessibleText(field.getPromptText());
        } else if (input instanceof final ComboBoxBase<?> box) {
            box.setAccessibleText(box.getPromptText());
        }
    }

    /// Creates a converter for non-editable choice boxes and combo boxes.
    ///
    /// @param toText turns a value into its display text
    /// @param <T>    the value type
    /// @return the converter; `fromString` is not supported
    static <T> StringConverter<T> readOnly(final Function<T, String> toText) {
        return new StringConverter<>() {
            @Override
            public String toString(final T value) {
                return value == null ? "" : toText.apply(value);
            }

            @Override
            public T fromString(final String text) {
                throw new UnsupportedOperationException();
            }
        };
    }

    /// Sets up a spinner for whole numbers whose text field only accepts digits.
    ///
    /// Unlike the default converter, an empty or out-of-range entry never throws or produces a
    /// `null` value: it is clamped to the range or falls back to the current value, and the
    /// field shows the value again when it loses the focus.
    ///
    /// @param spinner the spinner
    /// @param min     the smallest value
    /// @param max     the largest value
    /// @param initial the initial value
    static void integerSpinner(final Spinner<Integer> spinner, final int min, final int max, final int initial) {
        final var factory = new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, initial);
        factory.setConverter(new StringConverter<>() {
            @Override
            public String toString(final Integer value) {
                return value == null ? "" : value.toString();
            }

            @Override
            public Integer fromString(final String text) {
                try {
                    return Math.clamp(Long.parseLong(text.strip()), min, max);
                } catch (NumberFormatException _) {
                    return factory.getValue();
                }
            }
        });
        spinner.setValueFactory(factory);
        final var editor = spinner.getEditor();
        editor.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\d{0,10}") ? change : null));
        editor.focusedProperty().subscribe(focused -> {
            if (!focused) {
                // after the spinner has committed the text
                Platform.runLater(() -> editor.setText(factory.getConverter().toString(factory.getValue())));
            }
        });
    }

    /// Sets a font family that can display the text, if the default font cannot.
    ///
    /// Only the family is set, so the font size still follows the settings. The style also
    /// reaches popups owned by the node, such as the calendar of a date picker.
    ///
    /// @param node the node showing the text
    /// @param text the text, may be `null`
    static void applyScriptFont(final Node node, final String text) {
        final var style = scriptFontStyle(text);
        if (!style.equals(node.getStyle())) {
            node.setStyle(style);
        }
    }

    /// Returns the item of the row a table cell belongs to.
    ///
    /// @param cell the cell
    /// @param <S>  the type of the rows
    /// @return the item, or `null` if the cell is empty
    static <S> S rowItem(final TableCell<S, ?> cell) {
        return cell.isEmpty() || cell.getTableRow() == null ? null : cell.getTableRow().getItem();
    }

    /// Shows a text as tooltip of a control, reusing its tooltip.
    ///
    /// Table cells are updated often, every second in live mode; replacing the tooltip each time
    /// would hide a tooltip the user is just reading.
    ///
    /// @param control the control, typically a table cell
    /// @param text    the text, or `null` for no tooltip
    static void showTooltip(final Control control, final String text) {
        final var tooltip = control.getTooltip();
        if (text == null) {
            control.setTooltip(null);
        } else if (tooltip == null) {
            control.setTooltip(tooltip(text));
        } else if (!text.equals(tooltip.getText())) {
            tooltip.setText(text);
            tooltip.setStyle(scriptFontStyle(text));
        }
    }

    /// Creates a tooltip whose font can display the text.
    ///
    /// Tooltips are shown in their own window and do not inherit the font of their node.
    ///
    /// @param text the text
    /// @return the tooltip
    static Tooltip tooltip(final String text) {
        final var tooltip = new Tooltip(text);
        tooltip.setStyle(scriptFontStyle(text));
        return tooltip;
    }

    private static String scriptFontStyle(final String text) {
        return SCRIPT_FONTS.familyFor(text, Controls::isInstalled)
                .map("-fx-font-family: \"%s\";"::formatted)
                .orElse("");
    }

    private static boolean isInstalled(final String family) {
        if (installedFamilies == null) {
            installedFamilies = Set.copyOf(Font.getFamilies());
        }
        return installedFamilies.contains(family);
    }
}
