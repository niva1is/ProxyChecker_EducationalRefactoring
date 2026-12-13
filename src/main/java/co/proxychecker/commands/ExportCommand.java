package co.proxychecker.commands;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javafx.scene.control.Alert;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;

import co.proxychecker.core.ProxyExporter;
import co.proxychecker.gui.AlertBox;
import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyStatus;
import co.proxychecker.components.entities.ProxyAnonymity;

/**
 * Exports proxies to disk.
 */
public final class ExportCommand {

    private ExportCommand() {
    }

    /**
     * Asks for a destination file and saves all loaded proxies to it, one {@code ip:port} per line.
     */
    public static void save(ListView<String> listView) {
        if (listView.getItems().isEmpty()) {
            AlertBox.show(Alert.AlertType.INFORMATION, "No Proxies",
                    "There's currently no proxies loaded to export!");
            return;
        }

        saveFile(false, writer -> {
            for (String ipPort : listView.getItems()) {
                writer.write(ipPort);
                writer.write('\n');
            }
        }, "Proxies Exported", "All proxies have been successfully exported to disk!", "data");
    }

    /**
     * Asks for a destination file and exports the whole result table to it as CSV.
     */
    public static void save(TableView<Proxy> tableView) {
        if (tableView.getItems().isEmpty()) {
            AlertBox.show(Alert.AlertType.INFORMATION, "No Data",
                    "There's currently no data to export!");
            return;
        }
        saveFile(true, writer -> ProxyExporter.writeCsv(tableView.getItems(), writer),
            "Table Exported", "The table has been successfully exported to disk!", "table");
    }

    /**
     * Asks for a destination file and saves the checked proxies matching the given status and
     * anonymity to it, one {@code ip:port} per line.
     *
     * @param proxyAnonymity required anonymity, or null for any anonymity
     */
    public static void save(TableView<Proxy> tableView, ProxyStatus proxyStatus, ProxyAnonymity proxyAnonymity) {
        if (tableView.getItems().isEmpty()) {
            AlertBox.show(Alert.AlertType.INFORMATION, "No Data",
                    "There's currently no data to export!");
            return;
        }
        saveFile(false, writer -> {
            for (Proxy proxy : tableView.getItems()) {
                if (ProxyExporter.matches(proxy, proxyStatus, proxyAnonymity)) {
                    writer.write(proxy.getSpec()); // as loaded, keeping credentials
                    writer.write('\n');
                }
            }
        }, "Data Exported", "The data has been successfully exported to disk!", "data");
    }

    private static void saveFile(boolean csv, ExportWriter exportWriter, String successTitle,
                                 String successMessage, String errorTarget) {
        File file = FileCommand.getFileToSave(csv);
        if (file == null) {
            return;
        }

        try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            exportWriter.write(writer);
            AlertBox.show(Alert.AlertType.INFORMATION, successTitle, successMessage);
        } catch (IOException e) {
            AlertBox.show(Alert.AlertType.ERROR, "Export Failed",
                    "Unable to export the " + errorTarget + ". Error: " + e.getMessage());
        }
    }

    @FunctionalInterface
    private interface ExportWriter {
        void write(BufferedWriter writer) throws IOException;
    }
}
