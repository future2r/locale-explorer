package name.ulbricht.locale.explorer.ui;

import java.util.ResourceBundle;

import name.ulbricht.locale.explorer.model.AppState;
import name.ulbricht.locale.explorer.model.PreferencesStore;

/// Everything a category view needs from its surroundings.
///
/// @param state     the application state
/// @param store     the preferences store, for input histories
/// @param resources the translated texts
/// @param codePanel shows the Java code of the selected result
public record CategoryContext(AppState state, PreferencesStore store, ResourceBundle resources,
                              CodePanel codePanel) {
}
