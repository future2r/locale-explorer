package name.ulbricht.locale.explorer.ui;

import java.util.List;
import java.util.ResourceBundle;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import name.ulbricht.locale.explorer.i18n.Messages;
import name.ulbricht.locale.explorer.text.Fact;

/// Shows locale-independent [Fact]s in two columns: label and value.
///
/// Selecting a row sends its Java code to the code panel.
final class FactTable {

    private final TableView<Fact> table;
    private final ResourceBundle resources;
    private final CodePanel codePanel;
    private boolean restoring;

    /// Sets up the table.
    ///
    /// @param table       the table to manage
    /// @param labelHeader the header of the label column
    /// @param valueHeader the header of the value column
    /// @param context     the category context
    FactTable(final TableView<Fact> table, final String labelHeader, final String valueHeader,
              final CategoryContext context) {
        this.table = table;
        this.resources = context.resources();
        this.codePanel = context.codePanel();

        final var labelColumn = new TableColumn<Fact, String>(labelHeader);
        labelColumn.setSortable(false);
        labelColumn.setPrefWidth(320);
        labelColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(label(features.getValue())));
        final var valueColumn = new TableColumn<Fact, String>(valueHeader);
        valueColumn.setSortable(false);
        valueColumn.setPrefWidth(420);
        valueColumn.setCellValueFactory(features -> new ReadOnlyStringWrapper(value(features.getValue())));
        // Values are mostly code, IDs and numbers: always left to right. Labels follow the UI.
        valueColumn.setCellFactory(_ -> new TableCell<>() {
            {
                setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
            }

            @Override
            protected void updateItem(final String item, final boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                Controls.applyScriptFont(this, empty ? null : item);
                Controls.showTooltip(this, empty || item == null ? null : item);
            }
        });
        table.getColumns().setAll(List.of(labelColumn, valueColumn));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getSelectionModel().selectedItemProperty().subscribe(fact -> {
            if (fact != null && table.isFocused() && !this.restoring) {
                this.codePanel.show(this, fact.code());
            }
        });
        table.focusedProperty().subscribe(focused -> {
            if (focused && selected() != null) {
                this.codePanel.show(this, selected().code());
            }
        });

        final var copyValue = new MenuItem(this.resources.getString("context.copyValue"));
        copyValue.setOnAction(_ -> Controls.copyToClipboard(selected() == null ? null : value(selected())));
        final var copyCode = new MenuItem(this.resources.getString("context.copyCode"));
        copyCode.setOnAction(_ -> Controls.copyToClipboard(selected() == null ? null : selected().code()));
        table.setContextMenu(new ContextMenu(copyValue, copyCode));
    }

    /// Sets the rows.
    ///
    /// @param facts the facts
    void setFacts(final List<Fact> facts) {
        // The same rows with new values, as every second in live mode, keep their selection.
        final var sameRows = rowKeys(this.table.getItems()).equals(rowKeys(facts));
        final var selected = this.table.getSelectionModel().getSelectedIndex();
        this.restoring = true;
        try {
            this.table.getItems().setAll(facts);
            this.table.getSelectionModel().clearSelection();
            // clearSelection() also removes the focus that setAll() put on the first row
            if (sameRows && selected >= 0) {
                this.table.getSelectionModel().select(selected);
            }
        } finally {
            this.restoring = false;
        }
        final var code = selected() == null ? null : selected().code();
        if (this.table.isFocused()) {
            this.codePanel.show(this, code);
        } else {
            this.codePanel.update(this, code);
        }
    }

    private static List<List<Object>> rowKeys(final List<Fact> facts) {
        return facts.stream().map(fact -> List.<Object>of(fact.labelKey(), fact.labelArgs())).toList();
    }

    private Fact selected() {
        return this.table.getSelectionModel().getSelectedItem();
    }

    private String label(final Fact fact) {
        return label(fact, this.resources);
    }

    /// Returns the label of a fact as shown in the table.
    ///
    /// @param fact      the fact
    /// @param resources the messages of the UI language
    /// @return the label
    static String label(final Fact fact, final ResourceBundle resources) {
        return fact.labelArgs().isEmpty()
                ? resources.getString(fact.labelKey())
                : Messages.format(resources, fact.labelKey(), fact.labelArgs().toArray());
    }

    private String value(final Fact fact) {
        return value(fact, this.resources);
    }

    /// Returns the value of a fact as shown in the table: translated if it has a value key,
    /// a dash if it is empty.
    ///
    /// @param fact      the fact
    /// @param resources the messages of the UI language
    /// @return the value
    static String value(final Fact fact, final ResourceBundle resources) {
        if (fact.valueKey() != null) {
            return resources.getString(fact.valueKey());
        }
        final var value = fact.value();
        return value.isEmpty() ? "–" : value;
    }
}
