package co.proxychecker.commands;

import java.io.File;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.List;

import javafx.scene.control.Alert;
import javafx.scene.control.ListView;

import co.proxychecker.components.entities.Proxy;
import co.proxychecker.core.ProxyFileImporter;
import co.proxychecker.core.ProxyListReader;
import co.proxychecker.gui.AlertBox;

/**
 * Loads proxies ({@code host:port}, {@code user:pass@host:port} or {@code host:port:user:pass}) from files or user input onto a ListView.
 */
public final class LoadCommand {

    private LoadCommand() {
    }

    /**
     * Adds the valid, not yet loaded proxies of one or more files to the view.
     *
     * @param view  list to add the proxies to
     * @param files files to load, or null to ask the user with a dialog
     */
    public static void file(ListView<String> view, List<File> files) {
        List<File> selected = files == null ? FileCommand.getFilesToOpen() : files;
        if (selected == null) {
            return;
        }
        List<String> added = ProxyFileImporter.importFiles(selected, view.getItems(), LoadCommand::showImportError);
        // a single bulk update instead of one change event (and UI refresh) per line
        view.getItems().addAll(added);
    }

    private static void showImportError(File file, IOException error) {
        if (error instanceof NoSuchFileException) {
            AlertBox.show(Alert.AlertType.INFORMATION, "File Not Found",
                    "The file you selected: " + file.getName() + ", doesn't seem to exist!");
        } else {
            AlertBox.show(Alert.AlertType.ERROR, "File Exception",
                    "Unable to read the file " + file.getName() + ". Error: " + error.getMessage());
        }
    }

    /**
     * Adds a single proxy entered by the user, telling them if it is invalid or already loaded.
     */
    public static void string(String input, ListView<String> view) {
        String value = ProxyListReader.normalize(input);
        if (!Proxy.isValidFormat(value)) {
            AlertBox.show(Alert.AlertType.ERROR, "Invalid Proxy Format",
                    "You must enter a valid proxy in the format host:port, user:pass@host:port or host:port:user:pass");
        } else if (view.getItems().contains(value)) {
            AlertBox.show(Alert.AlertType.INFORMATION, "Already Loaded",
                    "The proxy you entered is already loaded and is ready to be checked!");
        } else {
            view.getItems().add(value);
        }
    }
}
