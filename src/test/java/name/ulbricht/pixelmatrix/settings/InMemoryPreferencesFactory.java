package name.ulbricht.pixelmatrix.settings;

import java.util.HashMap;
import java.util.Map;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.Preferences;
import java.util.prefs.PreferencesFactory;

/// Keeps all preferences in memory, so the tests never touch those of the user. The system property
/// `java.util.prefs.PreferencesFactory` (`test.jvm.options` in the POM) names this class.
public final class InMemoryPreferencesFactory implements PreferencesFactory {

    private static Preferences userRoot = new Node(null, "");
    private static final Preferences SYSTEM_ROOT = new Node(null, "");

    /// Created by [Preferences] through reflection.
    public InMemoryPreferencesFactory() {
    }

    /// Removes all preferences of the user; for the isolation of tests.
    public static void reset() {
        userRoot = new Node(null, "");
    }

    @Override
    public Preferences userRoot() {
        return userRoot;
    }

    @Override
    public Preferences systemRoot() {
        return SYSTEM_ROOT;
    }

    private static final class Node extends AbstractPreferences {

        private final Map<String, String> values = new HashMap<>();
        private final Map<String, Node> children = new HashMap<>();

        Node(final Node parent, final String name) {
            super(parent, name);
        }

        @Override
        protected void putSpi(final String key, final String value) {
            this.values.put(key, value);
        }

        @Override
        protected String getSpi(final String key) {
            return this.values.get(key);
        }

        @Override
        protected void removeSpi(final String key) {
            this.values.remove(key);
        }

        @Override
        protected void removeNodeSpi() {
            this.values.clear();
        }

        @Override
        protected String[] keysSpi() {
            return this.values.keySet().toArray(String[]::new);
        }

        @Override
        protected String[] childrenNamesSpi() {
            return this.children.keySet().toArray(String[]::new);
        }

        @Override
        protected AbstractPreferences childSpi(final String name) {
            return this.children.computeIfAbsent(name, key -> new Node(this, key));
        }

        @Override
        protected void syncSpi() {
            // nothing is stored
        }

        @Override
        protected void flushSpi() {
            // nothing is stored
        }
    }
}
