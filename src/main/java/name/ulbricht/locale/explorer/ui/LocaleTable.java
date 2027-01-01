package name.ulbricht.locale.explorer.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.css.PseudoClass;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TablePosition;
import javafx.scene.control.TableView;
import javafx.scene.shape.Rectangle;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.text.CodePoints;
import name.ulbricht.locale.explorer.text.LocaleProperty;

/// Shows [LocaleProperty] rows with one column per locale.
///
/// Each value is displayed in the direction of its text. Selecting a cell sends the Java code for
/// that row and locale to the code panel; the context menu copies the value, the code or the code
/// points.
final class LocaleTable {

    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty-value");
    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error-value");
    private static final PseudoClass HIGHLIGHT = PseudoClass.getPseudoClass("differs");
    private static final String NO_VALUE = "–";
    private static final String ERROR_PREFIX = "⚠ ";

    private final TableView<LocaleProperty> table;
    private final ResourceBundle resources;
    private final CodePanel codePanel;
    private final TableColumn<LocaleProperty, String> labelColumn;
    private List<Locale> locales = List.of();
    private boolean visualize;
    private boolean restoring;

    /// Sets up the table.
    ///
    /// @param table       the table to manage
    /// @param labelHeader the header of the first column
    /// @param context     the category context
    LocaleTable(final TableView<LocaleProperty> table, final String labelHeader, final CategoryContext context) {
        this.table = table;
        this.resources = context.resources();
        this.codePanel = context.codePanel();

        this.labelColumn = labelColumn(labelHeader);

        table.getSelectionModel().setCellSelectionEnabled(true);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setContextMenu(contextMenu());
        table.getColumns().setAll(List.of(this.labelColumn));
        connectCodePanel();
    }

    private void connectCodePanel() {
        // Only a table the user works with may change the code panel; tables on hidden tabs
        // also get a focused cell when their rows are set.
        this.table.getFocusModel().focusedCellProperty().subscribe(position -> {
            if (this.table.isFocused() && !this.restoring) {
                this.codePanel.show(this.table, code(position));
            }
        });
        this.table.focusedProperty().subscribe(focused -> {
            if (focused) {
                this.codePanel.show(this.table, code(this.table.getFocusModel().getFocusedCell()));
            }
        });
    }

    /// Sets the locale columns.
    ///
    /// The columns are only rebuilt if the locales changed, so that column widths set by the user
    /// and the scroll position stay.
    ///
    /// @param locales the locales, one column each
    void setLocales(final List<Locale> locales) {
        if (this.locales.equals(locales)) {
            return;
        }
        this.locales = List.copyOf(locales);
        final var columns = new ArrayList<TableColumn<LocaleProperty, ?>>();
        columns.add(this.labelColumn);
        for (final var locale : this.locales) {
            columns.add(localeColumn(locale));
        }
        keepingSelection(true, () -> this.table.getColumns().setAll(columns));
    }

    /// Sets the rows.
    ///
    /// If the rows are the same as before (same labels, as when the instant changes in live
    /// mode), the selected cells stay selected, so that the table can still be worked with.
    /// Otherwise the selection is cleared.
    ///
    /// @param rows the rows
    void setRows(final List<LocaleProperty> rows) {
        final var sameRows = rowKeys(this.table.getItems()).equals(rowKeys(rows));
        keepingSelection(sameRows, () -> this.table.getItems().setAll(rows));
    }

    private static List<List<Object>> rowKeys(final List<LocaleProperty> rows) {
        return rows.stream().map(row -> List.<Object>of(row.labelKey(), row.literal(), row.labelArgs())).toList();
    }

    /// Identifies a cell by its row index and the key of its column, see [#columnKey].
    private record CellKey(int row, Object column) {
    }

    /// Runs a change of rows or columns and, if wanted, selects the same cells afterwards.
    ///
    /// Cells whose row or locale column is gone are dropped. The code panel is updated once
    /// at the end, not for each intermediate selection, so it does not flicker in live mode.
    private void keepingSelection(final boolean keep, final Runnable change) {
        final var selected = this.table.getSelectionModel().getSelectedCells().stream()
                .map(this::cellKey)
                .toList();
        final var focused = Optional.ofNullable(this.table.getFocusModel().getFocusedCell()).map(this::cellKey);
        this.restoring = true;
        try {
            change.run();
            this.table.getSelectionModel().clearSelection();
            // clearSelection() also removes the focus that setAll() put on the first row
            if (keep) {
                selected.forEach(this::select);
                focused.ifPresent(this::focus);
            }
        } finally {
            this.restoring = false;
        }
        this.codePanel.refresh(this.table, code(this.table.getFocusModel().getFocusedCell()));
    }

    private void select(final CellKey cell) {
        column(cell).ifPresent(column -> this.table.getSelectionModel().select(cell.row(), column));
    }

    private void focus(final CellKey cell) {
        column(cell).ifPresent(column -> this.table.getFocusModel().focus(cell.row(), column));
    }

    private CellKey cellKey(final TablePosition<?, ?> position) {
        return new CellKey(position.getRow(), columnKey(position.getTableColumn()));
    }

    /// Returns the locale of a column; the label column, also used for "no column", is its own key.
    private Object columnKey(final TableColumn<?, ?> column) {
        return column == null || column == this.labelColumn ? this.labelColumn : column.getUserData();
    }

    /// Returns the column of a cell, or empty if the table no longer has the cell.
    private Optional<TableColumn<LocaleProperty, ?>> column(final CellKey cell) {
        if (!hasRow(cell.row())) {
            return Optional.empty();
        }
        return this.table.getColumns().stream()
                .filter(column -> columnKey(column).equals(cell.column()))
                .findFirst();
    }

    private boolean hasRow(final int row) {
        return row >= 0 && row < this.table.getItems().size();
    }

    /// Highlights invisible and look-alike characters in place, see [MarkedText].
    ///
    /// Copying a value always copies the original text.
    ///
    /// @param visualize whether to highlight special characters
    void setVisualizeSpecialCharacters(final boolean visualize) {
        this.visualize = visualize;
        this.table.refresh();
    }

    private String label(final LocaleProperty row) {
        final String label;
        if (row.literal()) {
            label = row.labelKey();
        } else if (row.labelArgs().isEmpty()) {
            label = this.resources.getString(row.labelKey());
        } else {
            label = Messages.format(this.resources, row.labelKey(), row.labelArgs().toArray());
        }
        return row.descriptionKey() == null ? label : label + "  —  " + this.resources.getString(row.descriptionKey());
    }

    private TableColumn<LocaleProperty, String> labelColumn(final String header) {
        final var column = new TableColumn<LocaleProperty, String>(header);
        column.setSortable(false);
        column.setReorderable(false);
        column.setPrefWidth(220);
        column.setCellValueFactory(features -> new ReadOnlyStringWrapper(label(features.getValue())));
        column.setCellFactory(_ -> new LabelCell());
        return column;
    }

    private TableColumn<LocaleProperty, String> localeColumn(final Locale locale) {
        final var column = new TableColumn<LocaleProperty, String>(locale.toLanguageTag());
        column.setUserData(locale);
        column.setSortable(false);
        column.setPrefWidth(200);
        column.setCellValueFactory(features -> new ReadOnlyStringWrapper(value(features.getValue(), locale)));
        column.setCellFactory(_ -> new ValueCell(locale));
        return column;
    }

    private static final class LabelCell extends TextCell<LocaleProperty> {

        @Override
        protected void updateItem(final String item, final boolean empty) {
            super.updateItem(item, empty);
            // Labels that are code, such as patterns, are always left to right.
            final var row = Controls.rowItem(this);
            setNodeOrientation(row != null && row.literal()
                    ? NodeOrientation.LEFT_TO_RIGHT
                    : NodeOrientation.INHERIT);
        }
    }

    private final class ValueCell extends TableCell<LocaleProperty, String> {

        private final Locale locale;

        ValueCell(final Locale locale) {
            this.locale = locale;
            // Highlighted values never wrap; cut them off at the cell border instead.
            final var clip = new Rectangle();
            clip.widthProperty().bind(widthProperty());
            clip.heightProperty().bind(heightProperty());
            setClip(clip);
        }

        @Override
        protected void updateItem(final String item, final boolean empty) {
            super.updateItem(item, empty);
            setNodeOrientation(Controls.orientation(item, this.locale));
            if (empty || item == null) {
                clear();
            } else {
                show(item);
            }
        }

        private void clear() {
            setText(null);
            setGraphic(null);
            Controls.applyScriptFont(this, null);
            Controls.showTooltip(this, null);
            pseudoClassStateChanged(EMPTY, false);
            pseudoClassStateChanged(ERROR, false);
            pseudoClassStateChanged(HIGHLIGHT, false);
        }

        private void show(final String value) {
            if (LocaleTable.this.visualize && CodePoints.hasSpecialCharacters(value)) {
                setText(null);
                setGraphic(MarkedText.of(value));
            } else {
                setText(value.isEmpty() ? NO_VALUE : value);
                setGraphic(null);
            }
            Controls.applyScriptFont(this, value);
            Controls.showTooltip(this, tooltipText(value));
            pseudoClassStateChanged(EMPTY, value.isEmpty());
            pseudoClassStateChanged(ERROR, value.startsWith(ERROR_PREFIX));
            final var row = Controls.rowItem(this);
            pseudoClassStateChanged(HIGHLIGHT, row != null && isHighlighted(row, this.locale));
        }

        private static String tooltipText(final String value) {
            if (value.isEmpty()) {
                return null;
            }
            return CodePoints.hasSpecialCharacters(value) ? value + "\n" + CodePoints.describe(value) : value;
        }
    }

    private static boolean isHighlighted(final LocaleProperty row, final Locale locale) {
        try {
            return row.highlight() != null && row.highlight().test(locale);
        } catch (RuntimeException _) {
            return false;
        }
    }

    private static String value(final LocaleProperty row, final Locale locale) {
        try {
            final var value = row.value().apply(locale);
            return Objects.requireNonNullElse(value, "");
        } catch (final RuntimeException e) {
            return ERROR_PREFIX + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : ": " + e.getMessage());
        }
    }

    /// Returns the Java code of a cell, or `null` if there is none, also if the locale does not
    /// support the call; the cell shows the error then.
    private String code(final TablePosition<?, ?> position) {
        final var row = selectedRow(position);
        final var locale = row == null ? null : localeOf(position);
        if (locale == null) {
            return null;
        }
        try {
            return row.code().apply(locale);
        } catch (RuntimeException _) {
            return null;
        }
    }

    /// Returns the locale of the column of a cell; for the label column the first locale.
    private Locale localeOf(final TablePosition<?, ?> position) {
        if (position.getTableColumn() != null
                && position.getTableColumn().getUserData() instanceof final Locale columnLocale) {
            return columnLocale;
        }
        return this.locales.isEmpty() ? null : this.locales.getFirst();
    }

    private LocaleProperty selectedRow(final TablePosition<?, ?> position) {
        if (position == null || !hasRow(position.getRow())) {
            return null;
        }
        return this.table.getItems().get(position.getRow());
    }

    private ContextMenu contextMenu() {
        final var copyValue = new MenuItem(this.resources.getString("context.copyValue"));
        copyValue.setOnAction(_ -> Controls.copyToClipboard(selectedText()));
        final var copyCode = new MenuItem(this.resources.getString("context.copyCode"));
        copyCode.setOnAction(_ -> Controls.copyToClipboard(code(this.table.getFocusModel().getFocusedCell())));
        final var copyCodePoints = new MenuItem(this.resources.getString("context.copyCodePoints"));
        copyCodePoints.setOnAction(_ -> Controls.copyToClipboard(CodePoints.describeWithNames(selectedText())));
        return new ContextMenu(copyValue, copyCode, copyCodePoints);
    }

    private String selectedText() {
        final var position = this.table.getFocusModel().getFocusedCell();
        if (selectedRow(position) == null || position.getTableColumn() == null) {
            return "";
        }
        final var data = position.getTableColumn().getCellData(position.getRow());
        return data == null ? "" : data.toString();
    }
}
