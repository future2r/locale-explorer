package name.ulbricht.locale.explorer.ui;

import javafx.scene.control.TableCell;

/// A table cell that shows its text in a font that can display it, and again as tooltip.
///
/// @param <S> the type of the rows
class TextCell<S> extends TableCell<S, String> {

    @Override
    protected void updateItem(final String item, final boolean empty) {
        super.updateItem(item, empty);
        final var text = empty ? null : item;
        setText(text);
        Controls.applyScriptFont(this, text);
        Controls.showTooltip(this, text);
    }
}
