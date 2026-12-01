package name.ulbricht.locale.explorer.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.function.Consumer;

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
import name.ulbricht.locale.explorer.text.TextDirection;

/// Shows [LocaleProperty] rows with one column per locale.
///
/// Each locale column takes the text direction of its locale. Selecting a cell sends the Java
/// code for that row and locale to the code panel; the context menu copies the value, the
/// code or the code points.
final class LocaleTable {

    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty-value");
    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error-value");
    private static final PseudoClass HIGHLIGHT = PseudoClass.getPseudoClass("differs");
    private static final String NO_VALUE = "–";
    private static final String ERROR_PREFIX = "⚠ ";

    private final TableView<LocaleProperty> table;
    private final ResourceBundle resources;
    private final Consumer<String> codeSink;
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
        this.codeSink = context.codeSink();

        this.labelColumn = new TableColumn<>(labelHeader);
        this.labelColumn.setSortable(false);
        this.labelColumn.setReorderable(false);
        this.labelColumn.setPrefWidth(220);
        this.labelColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(label(features.getValue())));
        this.labelColumn.setCellFactory(_ -> new TableCell<>() {
            @Override
            protected void updateItem(final String item, final boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                Controls.applyScriptFont(this, empty ? null : item);
                Controls.showTooltip(this, empty || item == null ? null : item);
                // Labels that are code, such as patterns, are always left to right.
                final var row = empty || getTableRow() == null ? null : getTableRow().getItem();
                setNodeOrientation(row != null && row.literal()
                        ? NodeOrientation.LEFT_TO_RIGHT
                        : NodeOrientation.INHERIT);
            }
        });

        table.getSelectionModel().setCellSelectionEnabled(true);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        // Only a table the user works with may change the code panel; tables on hidden tabs
        // also get a focused cell when their rows are set.
        table.getFocusModel().focusedCellProperty().subscribe(position -> {
            if (table.isFocused() && !this.restoring) {
                showCode(position);
            }
        });
        table.focusedProperty().subscribe(focused -> {
            if (focused) {
                showCode(table.getFocusModel().getFocusedCell());
            }
        });
        table.setContextMenu(contextMenu());
        table.getColumns().setAll(List.of(this.labelColumn));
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

    /// Runs a change of rows or columns and, if wanted, selects the same cells afterwards.
    ///
    /// Cells are identified by row index and by the locale of their column (or the label
    /// column); cells whose locale column is gone are dropped. The code panel is updated once
    /// at the end, not for each intermediate selection, so it does not flicker in live mode.
    private void keepingSelection(final boolean keep, final Runnable change) {
        record Cell(int row, Object column) {
        }
        final var selected = this.table.getSelectionModel().getSelectedCells().stream()
                .map(position -> new Cell(position.getRow(), columnKey(position.getTableColumn())))
                .toList();
        final var focused = this.table.getFocusModel().getFocusedCell();
        final var focusedCell = focused == null ? null
                : new Cell(focused.getRow(), columnKey(focused.getTableColumn()));
        this.restoring = true;
        try {
            change.run();
            this.table.getSelectionModel().clearSelection();
            // clearSelection() also removes the focus that setAll() put on the first row
            if (keep) {
                for (final var cell : selected) {
                    column(cell.column()).filter(_ -> cell.row() >= 0 && cell.row() < this.table.getItems().size())
                            .ifPresent(column -> this.table.getSelectionModel().select(cell.row(), column));
                }
                if (focusedCell != null && focusedCell.row() >= 0 && focusedCell.row() < this.table.getItems().size()) {
                    column(focusedCell.column())
                            .ifPresent(column -> this.table.getFocusModel().focus(focusedCell.row(), column));
                }
            }
        } finally {
            this.restoring = false;
        }
        if (this.table.isFocused()) {
            showCode(this.table.getFocusModel().getFocusedCell());
        }
    }

    private Object columnKey(final TableColumn<?, ?> column) {
        return column == null || column == this.labelColumn ? this.labelColumn : column.getUserData();
    }

    private Optional<TableColumn<LocaleProperty, ?>> column(final Object key) {
        if (key == this.labelColumn) {
            return Optional.of(this.labelColumn);
        }
        return this.table.getColumns().stream()
                .filter(column -> key != null && key.equals(column.getUserData()))
                .findFirst();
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

    private TableColumn<LocaleProperty, String> localeColumn(final Locale locale) {
        final var column = new TableColumn<LocaleProperty, String>(locale.toLanguageTag());
        column.setUserData(locale);
        column.setSortable(false);
        column.setPrefWidth(200);
        column.setCellValueFactory(features -> new ReadOnlyStringWrapper(value(features.getValue(), locale)));
        final var orientation = TextDirection.isRightToLeft(locale)
                ? NodeOrientation.RIGHT_TO_LEFT
                : NodeOrientation.LEFT_TO_RIGHT;
        column.setCellFactory(_ -> new TableCell<>() {
            {
                setNodeOrientation(orientation);
                // Highlighted values never wrap; cut them off at the cell border instead.
                final var clip = new Rectangle();
                clip.widthProperty().bind(widthProperty());
                clip.heightProperty().bind(heightProperty());
                setClip(clip);
            }

            @Override
            protected void updateItem(final String item, final boolean empty) {
                super.updateItem(item, empty);
                final var blank = !empty && item != null && item.isEmpty();
                final var marked = !empty && item != null && LocaleTable.this.visualize
                        && CodePoints.hasSpecialCharacters(item);
                setText(empty || item == null || marked ? null : blank ? NO_VALUE : item);
                setGraphic(marked ? MarkedText.of(item) : null);
                Controls.applyScriptFont(this, empty ? null : item);
                Controls.showTooltip(this, empty || item == null || blank ? null :
                        CodePoints.hasSpecialCharacters(item) ? item + "\n" + CodePoints.describe(item) : item);
                pseudoClassStateChanged(EMPTY, blank);
                pseudoClassStateChanged(ERROR, !empty && item != null && item.startsWith(ERROR_PREFIX));
                final var row = empty || getTableRow() == null ? null : getTableRow().getItem();
                pseudoClassStateChanged(HIGHLIGHT, row != null && row.highlight() != null && highlight(row, locale));
            }
        });
        return column;
    }

    private static boolean highlight(final LocaleProperty row, final Locale locale) {
        try {
            return row.highlight().test(locale);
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

    private void showCode(final TablePosition<?, ?> position) {
        final var row = selectedRow(position);
        if (row == null) {
            this.codeSink.accept(null);
            return;
        }
        final var locale = localeOf(position);
        this.codeSink.accept(locale == null ? null : row.code().apply(locale));
    }

    /// Returns the locale of the column of a cell; for the label column the first locale.
    private Locale localeOf(final TablePosition<?, ?> position) {
        if (position.getTableColumn() != null
                && position.getTableColumn().getUserData() instanceof Locale columnLocale) {
            return columnLocale;
        }
        return this.locales.isEmpty() ? null : this.locales.getFirst();
    }

    private LocaleProperty selectedRow(final TablePosition<?, ?> position) {
        if (position == null || position.getRow() < 0 || position.getRow() >= this.table.getItems().size()) {
            return null;
        }
        return this.table.getItems().get(position.getRow());
    }

    private ContextMenu contextMenu() {
        final var copyValue = new MenuItem(this.resources.getString("context.copyValue"));
        copyValue.setOnAction(_ -> Controls.copyToClipboard(selectedText()));
        final var copyCode = new MenuItem(this.resources.getString("context.copyCode"));
        copyCode.setOnAction(_ -> {
            final var position = this.table.getFocusModel().getFocusedCell();
            final var row = selectedRow(position);
            if (row != null) {
                final var locale = localeOf(position);
                if (locale != null) {
                    Controls.copyToClipboard(row.code().apply(locale));
                }
            }
        });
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
