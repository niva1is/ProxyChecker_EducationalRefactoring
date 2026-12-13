package co.proxychecker.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;

import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyAnonymity;
import co.proxychecker.components.entities.ProxyStatus;
import co.proxychecker.components.entities.ProxyType;
import co.proxychecker.core.ProxyExporter;
import co.proxychecker.gui.AlertBox;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class ExportCommandTest {

    @TempDir
    Path tempDir;

    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(ready::countDown);
        assertTrue(ready.await(10, TimeUnit.SECONDS), "JavaFX did not start");
    }

    @Test
    void skipsSaveDialogWhenListIsEmpty() throws Exception {
        onFxThread(() -> {
            try (MockedStatic<FileCommand> dialog = mockStatic(FileCommand.class);
                 MockedStatic<AlertBox> alerts = mockStatic(AlertBox.class)) {
                ExportCommand.save(proxyList());

                dialog.verifyNoInteractions();
                verifyOnlyAlert(alerts, AlertType.INFORMATION, "No Proxies");
            }
        });
    }

    @Test
    void doesNotSaveOrNotifyWhenDialogIsCancelled() throws Exception {
        runExport(null, false,
                () -> ExportCommand.save(proxyList("first.test:80")),
                MockedStatic::verifyNoInteractions);

        try (Stream<Path> files = Files.list(tempDir)) {
            assertEquals(0L, files.count());
        }
    }

    @Test
    void savesLoadedProxiesInInputOrder() throws Exception {
        Path output = tempDir.resolve("proxies.txt");

        runExport(output, false,
                () -> ExportCommand.save(proxyList("first.test:80", "second.test:3128")),
                alerts -> verifyOnlyAlert(alerts, AlertType.INFORMATION, "Proxies Exported"));

        assertEquals("first.test:80\nsecond.test:3128\n", Files.readString(output));
    }

    @Test
    void usesCsvDialogAndSavesResultsToSelectedFile() throws Exception {
        Path output = tempDir.resolve("results.csv");
        Proxy result = checkedProxy("first.test:80", ProxyStatus.ALIVE, ProxyAnonymity.ELITE);

        runExport(output, true,
                () -> ExportCommand.save(proxyTable(result)),
                alerts -> verifyOnlyAlert(alerts, AlertType.INFORMATION, "Table Exported"));

        assertEquals(ProxyExporter.CSV_HEADER + "\n"
                + "first.test,80,,,HTTP,ALIVE,ELITE,,\n", Files.readString(output));
    }

    @Test
    void savesOnlyMatchingResultsInTheirOriginalTextFormat() throws Exception {
        Path output = tempDir.resolve("filtered.txt");
        String matchingSpec = "user:pass@first.test:80";
        Proxy matching = checkedProxy(matchingSpec, ProxyStatus.ALIVE, ProxyAnonymity.ELITE);
        Proxy wrongAnonymity =
                checkedProxy("second.test:80", ProxyStatus.ALIVE, ProxyAnonymity.ANONYMOUS);
        Proxy wrongStatus =
                checkedProxy("third.test:80", ProxyStatus.DEAD, ProxyAnonymity.ELITE);

        runExport(output, false,
                () -> ExportCommand.save(proxyTable(matching, wrongAnonymity, wrongStatus),
                        ProxyStatus.ALIVE, ProxyAnonymity.ELITE),
                alerts -> verifyOnlyAlert(alerts, AlertType.INFORMATION, "Data Exported"));

        assertEquals(matchingSpec + "\n", Files.readString(output));
    }

    @Test
    void replacesExistingFileContent() throws Exception {
        Path output = tempDir.resolve("proxies.txt");
        Files.writeString(output, "old content that should disappear\n");

        runExport(output, false,
                () -> ExportCommand.save(proxyList("first.test:80")),
                alerts -> verifyOnlyAlert(alerts, AlertType.INFORMATION, "Proxies Exported"));

        assertEquals("first.test:80\n", Files.readString(output));
    }

    @Test
    void createsEmptyFileWhenNoResultsMatch() throws Exception {
        Path output = tempDir.resolve("filtered.txt");
        Proxy result = checkedProxy("first.test:80", ProxyStatus.DEAD, ProxyAnonymity.ELITE);

        runExport(output, false,
                () -> ExportCommand.save(proxyTable(result), ProxyStatus.ALIVE, ProxyAnonymity.ELITE),
                alerts -> verifyOnlyAlert(alerts, AlertType.INFORMATION, "Data Exported"));

        assertEquals("", Files.readString(output));
    }

    @Test
    void showsOnlyErrorWhenDestinationIsADirectory() throws Exception {
        runExport(tempDir, false,
                () -> ExportCommand.save(proxyList("first.test:80")),
                alerts -> verifyOnlyAlert(alerts, AlertType.ERROR, "Export Failed"));
    }

    private static void runExport(Path output, boolean csv, Runnable export,
                                  Consumer<MockedStatic<AlertBox>> checkAlerts) throws Exception {
        onFxThread(() -> {
            try (MockedStatic<FileCommand> dialog = mockStatic(FileCommand.class);
                 MockedStatic<AlertBox> alerts = mockStatic(AlertBox.class)) {
                dialog.when(() -> FileCommand.getFileToSave(csv))
                        .thenReturn(output == null ? null : output.toFile());

                export.run();

                dialog.verify(() -> FileCommand.getFileToSave(csv));
                dialog.verifyNoMoreInteractions();
                checkAlerts.accept(alerts);
            }
        });
    }

    private static void verifyOnlyAlert(MockedStatic<AlertBox> alerts, AlertType type, String title) {
        alerts.verify(() -> AlertBox.show(eq(type), eq(title), anyString()));
        alerts.verifyNoMoreInteractions();
    }

    private static ListView<String> proxyList(String... entries) {
        return new ListView<>(FXCollections.observableArrayList(entries));
    }

    private static TableView<Proxy> proxyTable(Proxy... results) {
        TableView<Proxy> table = new TableView<>();
        table.getItems().addAll(results);
        return table;
    }

    private static Proxy checkedProxy(String spec, ProxyStatus status, ProxyAnonymity anonymity) {
        return new Proxy(spec, ProxyType.HTTP)
                .setProxyStatus(status)
                .setProxyAnonymity(anonymity);
    }

    private static void onFxThread(Runnable action) throws Exception {
        FutureTask<Void> task = new FutureTask<>(action, null);
        Platform.runLater(task);
        task.get(10, TimeUnit.SECONDS);
    }
}