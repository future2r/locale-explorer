package name.ulbricht.locale.explorer.ui;

import java.util.function.Supplier;

import javafx.beans.value.ObservableValue;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;

/// Shows the Java code of the result the user selected last.
///
/// The panel remembers where its code comes from, so that a view whose values change replaces
/// only its own code.
public final class CodePanel {

    private final TextArea area;
    private final String hint;
    private Object source;

    /// Creates the panel, showing the hint.
    ///
    /// @param area the text area
    /// @param hint the text shown if there is no code
    public CodePanel(final TextArea area, final String hint) {
        this.area = area;
        this.hint = hint;
        clear();
    }

    /// Removes the code.
    void clear() {
        show(null, null);
    }

    /// Shows the code of a result the user selected.
    ///
    /// @param newSource where the code comes from, typically a table
    /// @param code      the code, or `null` if there is none
    void show(final Object newSource, final String code) {
        this.source = newSource;
        final var text = code == null ? this.hint : code;
        if (text.equals(this.area.getText())) {
            // keep the scroll position when the same code is sent again, as in live mode
            return;
        }
        // Java code is always left to right; the hint follows the UI language.
        this.area.setNodeOrientation(code == null ? NodeOrientation.INHERIT : NodeOrientation.LEFT_TO_RIGHT);
        this.area.setText(text);
    }

    /// Shows the code of the selected result of a table while the user works with the table.
    ///
    /// The selection usually changes before the table gets the focus with the first click, and it
    /// does not change at all if the user comes back to the selected row; so both are observed.
    ///
    /// @param table     the table, which is also the source of the code
    /// @param selection the selected item or the focused cell
    /// @param code      returns the code of the selected result, or `null` if there is none
    void follow(final TableView<?> table, final ObservableValue<?> selection, final Supplier<String> code) {
        final Runnable show = () -> {
            final var selected = table.isFocused() ? code.get() : null;
            if (selected != null) {
                show(table, selected);
            }
        };
        selection.subscribe(show);
        table.focusedProperty().subscribe(show);
    }

    /// Brings the code up to date after the rows of a table changed.
    ///
    /// @param table the table, which is also the source of the code
    /// @param code  the code of the selected result, or `null` if there is none
    void refresh(final TableView<?> table, final String code) {
        if (table.isFocused()) {
            show(table, code);
        } else {
            update(table, code);
        }
    }

    /// Replaces the code after the values of its source changed.
    ///
    /// Does nothing if the panel shows the code of another source, or while the user works in the
    /// panel, for example to copy a part of the code in live mode.
    ///
    /// @param changedSource the source whose values changed
    /// @param code          the new code, or `null` if there is none
    void update(final Object changedSource, final String code) {
        if (changedSource == this.source && !this.area.isFocused()) {
            show(changedSource, code);
        }
    }
}
