package name.ulbricht.locale.explorer.model;

import java.util.prefs.Preferences;
import java.util.prefs.PreferencesFactory;

/// A [PreferencesFactory] that returns in-memory preference trees. Activated
/// via the system property `-Djava.util.prefs.PreferencesFactory`.
public final class InMemoryPreferencesFactory implements PreferencesFactory {

    private static final Preferences USER_ROOT = new InMemoryPreferences(null, "");
    private static final Preferences SYSTEM_ROOT = new InMemoryPreferences(null, "");

    /// Creates a new in-memory preferences factory.
    public InMemoryPreferencesFactory() {
    }

    @Override
    public Preferences userRoot() {
        return USER_ROOT;
    }

    @Override
    public Preferences systemRoot() {
        return SYSTEM_ROOT;
    }
}
