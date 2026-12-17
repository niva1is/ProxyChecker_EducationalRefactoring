package co.proxychecker.components;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

/** Reads and writes the user settings JSON file. */
final class SettingsStore {

    static final String CONFIG_FILE_NAME = "config.json";
    private static final Logger LOG = Logger.getLogger(SettingsStore.class.getName());
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private SettingsStore() {
    }

    static UserSettings loadConfig(Path path) {
        if (!Files.exists(path)) {
            UserSettings defaults = new UserSettings();
            try {
                writeConfig(path, defaults);
            } catch (IOException e) {
                LOG.log(Level.WARNING, "Unable to write default configuration file", e);
            }
            return defaults;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            UserSettings settings = GSON.fromJson(reader, UserSettings.class);
            if (settings != null) {
                return settings.sanitize();
            }
        } catch (IOException | JsonParseException e) {
            // Keep the broken file untouched so a hand-edited configuration isn't silently lost.
            LOG.log(Level.WARNING, "Unable to read configuration file " + path + ", using defaults", e);
        }
        return new UserSettings();
    }

    static void writeConfig(Path path, UserSettings settings) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        // Write to a temporary file first so a crash cannot truncate the existing configuration.
        Path tmp = Files.createTempFile(parent, CONFIG_FILE_NAME, ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(settings, writer);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
