package co.proxychecker.components;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages application constants and the user configuration file.
 * <p>
 * The configuration is loaded once and cached; {@link #saveConfig(UserSettings)} updates the cache, so
 * changes take effect immediately without re-reading the file from disk.
 */
public final class Settings {

    private static final Logger LOG = Logger.getLogger(Settings.class.getName());

    private static final String APPLICATION_VERSION = loadVersion();
    private static final String APPLICATION_NAME = "Proxy Checker";
    private static final String APPLICATION_URL = "https://proxychecker.co";
    private static final String APPLICATION_REPO = "https://github.com/faiqsohail/ProxyChecker/";

    private static UserSettings config;

    /**
     * Reads the version injected by Maven into application.properties, so the version is defined only once.
     */
    private static String loadVersion() {
        try (InputStream in = Settings.class.getResourceAsStream("/co/proxychecker/application.properties")) {
            if (in != null) {
                Properties properties = new Properties();
                properties.load(in);
                String version = properties.getProperty("version");
                if (version != null && !version.isEmpty() && !version.startsWith("${")) {
                    return version;
                }
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Unable to read application version", e);
        }
        return "0.0";
    }

    private Settings() {
    }

    public static String getApplicationName() {
        return APPLICATION_NAME;
    }

    public static String getApplicationUrl() {
        return APPLICATION_URL;
    }

    public static String getApplicationVersion() {
        return APPLICATION_VERSION;
    }

    public static String getApplicationRepo() {
        return APPLICATION_REPO;
    }

    /**
     * Gets the user configuration, loading it from disk on first use. Never returns null: a missing,
     * unreadable or corrupt configuration file falls back to the defaults.
     */
    public static synchronized UserSettings getConfig() {
        if (config == null) {
            config = SettingsStore.loadConfig(getConfigPath());
        }
        return config;
    }

    /**
     * Saves the given settings to disk and makes them the current configuration.
     *
     * @return whether the settings were written to disk successfully
     */
    public static synchronized boolean saveConfig(UserSettings userSettings) {
        config = userSettings;
        try {
            SettingsStore.writeConfig(getConfigPath(), userSettings);
            return true;
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "Unable to save configuration file", e);
            return false;
        }
    }

    private static Path getConfigPath() {
        return getSettingsFolder().toPath().resolve(SettingsStore.CONFIG_FILE_NAME);
    }

    /**
     * Gets the settings folder in the user's home directory.
     */
    public static File getSettingsFolder() {
        String safeName = APPLICATION_NAME.replace(' ', '_');
        return new File(System.getProperty("user.home"), "." + safeName);
    }
}
