package co.proxychecker.gui.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mockStatic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import co.proxychecker.commands.ExportCommand;
import co.proxychecker.commands.FileCommand;
import co.proxychecker.commands.LoadCommand;
import co.proxychecker.commands.ProxyCheckCommand;
import co.proxychecker.components.Settings;
import co.proxychecker.components.UserSettings;
import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyAnonymity;
import co.proxychecker.components.entities.ProxyStatus;
import co.proxychecker.gui.AlertBox;
import co.proxychecker.gui.Resources;
import co.proxychecker.gui.Window;

/** Drive the same menu labels before and after the removal of the ID-based switch. */
class ProxyCheckerMenuTest {
    private static final String OPEN = "Open\u2026";
    private static final String PREFERENCES = "Preferences\u2026";
    private static final String ABOUT = "About Proxy Checker";
    private static final String CSV = "Entire Table (.csv)";

    @BeforeAll
    static void startJavaFx() {
        if (System.getProperty("os.name").startsWith("Linux")) {
            assumeTrue(System.getenv("DISPLAY") != null, "JavaFX requires a display or Xvfb");
        }
        Platform.startup(() -> {});
    }

    @Test
    void openRequestsFileSelectionOnceWhenIdle() throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<LoadCommand> load = mockStatic(LoadCommand.class);
                 MockedStatic<ProxyCheckCommand> check = mockStatic(ProxyCheckCommand.class)) {
                check.when(ProxyCheckCommand::isRunning).thenReturn(false);
                menu.fire(OPEN);
                load.verify(() -> LoadCommand.file(menu.loaded, null));
                load.verifyNoMoreInteractions();
            }
        });
    }

    @Test
    void openIsIgnoredWhenCheckIsRunning() throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<LoadCommand> load = mockStatic(LoadCommand.class);
                 MockedStatic<ProxyCheckCommand> check = mockStatic(ProxyCheckCommand.class)) {
                check.when(ProxyCheckCommand::isRunning).thenReturn(true);
                menu.fire(OPEN);
                check.verify(ProxyCheckCommand::isRunning);
                load.verifyNoInteractions();
            }
        });
    }

    @Test
    void allProxiesExportsTheLoadedList() throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<ExportCommand> export = mockStatic(ExportCommand.class)) {
                menu.fire("All Proxies");
                export.verify(() -> ExportCommand.save(menu.loaded));
                export.verifyNoMoreInteractions();
            }
        });
    }

    static Stream<Arguments> filters() {
        return Stream.of(
                Arguments.of("All Alive Proxies", ProxyStatus.ALIVE, null),
                Arguments.of("Elite Proxies", ProxyStatus.ALIVE, ProxyAnonymity.ELITE),
                Arguments.of("Anonymous Proxies", ProxyStatus.ALIVE, ProxyAnonymity.ANONYMOUS),
                Arguments.of("Transparent Proxies", ProxyStatus.ALIVE, ProxyAnonymity.TRANSPARENT),
                Arguments.of("Dead Proxies", ProxyStatus.DEAD, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("filters")
    void filteredExportPassesTheSelectedCriteria(String label, ProxyStatus status, ProxyAnonymity anonymity)
            throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<ExportCommand> export = mockStatic(ExportCommand.class)) {
                menu.fire(label);
                export.verify(() -> ExportCommand.save(menu.table, status, anonymity));
                export.verifyNoMoreInteractions();
            }
        });
    }

    @Test
    void csvExportsTheEntireResultsTable() throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<ExportCommand> export = mockStatic(ExportCommand.class)) {
                menu.fire(CSV);
                export.verify(() -> ExportCommand.save(menu.table));
                export.verifyNoMoreInteractions();
            }
        });
    }

    @Test
    void preferencesOpensSettings() throws Throwable {
        verifyWindow(PREFERENCES, "Preferences", Resources.SETTINGS_VIEW);
    }

    @Test
    void aboutOpensApplicationInfo() throws Throwable {
        verifyWindow(ABOUT, "About", Resources.ABOUT_VIEW);
    }

    private static void verifyWindow(String label, String title, String view) throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<Window> windows = mockStatic(Window.class)) {
                menu.fire(label);
                windows.verify(() -> Window.show(title, view));
                windows.verifyNoMoreInteractions();
            }
        });
    }

    @Test
    void quitStopsCheckingOnceBeforeExitingSuccessfully(@TempDir Path temp) throws Exception {
        // The real Quit handler calls System.exit(0), so run it outside the test JVM.
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        Path agent = Path.of(Mockito.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path log = temp.resolve("quit.log");
        Process child = new ProcessBuilder(java.toString(), "-javaagent:" + agent, "-Duser.home=" + temp,
                "-cp", classpath, QuitProcess.class.getName())
                .redirectError(ProcessBuilder.Redirect.INHERIT).redirectOutput(log.toFile()).start();
        try {
            assertTrue(child.waitFor(30, TimeUnit.SECONDS), "Quit did not terminate the child JVM");
            String output = Files.readString(log);
            assertEquals(0, child.exitValue(), output);
            assertEquals(1, output.lines().filter("STOP_CALLED"::equals).count(), output);
        } finally {
            if (child.isAlive()) {
                child.destroyForcibly().waitFor();
            }
        }
    }

    public static final class QuitProcess {
        public static void main(String[] args) throws Throwable {
            Platform.startup(() -> {});
            try {
                withMenu(menu -> {
                    try (MockedStatic<ProxyCheckCommand> check = mockStatic(ProxyCheckCommand.class)) {
                        check.when(ProxyCheckCommand::stop).thenAnswer(call -> {
                            System.out.println("STOP_CALLED");
                            return null;
                        });
                        menu.fire("Quit");
                        throw new AssertionError("Quit returned without exiting");
                    }
                });
            } finally {
                Platform.exit();
            }
        }
    }

    @Test
    void emptyListWarnsWithoutOpeningFileChooser() throws Throwable {
        verifyEmptyExport("All Proxies", "No Proxies", "There's currently no proxies loaded to export!");
    }

    @Test
    void emptyTableWarnsWithoutOpeningFileChooser() throws Throwable {
        verifyEmptyExport(CSV, "No Data", "There's currently no data to export!");
    }

    private static void verifyEmptyExport(String label, String title, String text) throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<FileCommand> files = mockStatic(FileCommand.class);
                 MockedStatic<AlertBox> alerts = mockStatic(AlertBox.class)) {
                menu.fire(label);
                alerts.verify(() -> AlertBox.show(Alert.AlertType.INFORMATION, title, text));
                alerts.verifyNoMoreInteractions();
                files.verifyNoInteractions();
            }
        });
    }

    @Test
    void singleLoadedProxyIsWrittenOnce(@TempDir Path temp) throws Throwable {
        Path output = temp.resolve("proxies.txt");
        withMenu(menu -> {
            try (MockedStatic<FileCommand> files = mockStatic(FileCommand.class);
                 MockedStatic<AlertBox> alerts = mockStatic(AlertBox.class)) {
                files.when(() -> FileCommand.getFileToSave(false)).thenReturn(output.toFile());
                menu.loaded.getItems().add("192.0.2.1:8080");
                menu.fire("All Proxies");
                files.verify(() -> FileCommand.getFileToSave(false));
                alerts.verify(() -> AlertBox.show(Alert.AlertType.INFORMATION, "Proxies Exported",
                        "All proxies have been successfully exported to disk!"));
            }
        });
        assertEquals("192.0.2.1:8080\n", Files.readString(output));
    }

    @Test
    void openAndPreferencesAreDisabledOnlyDuringCheck() throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<ProxyCheckCommand> check = mockStatic(ProxyCheckCommand.class);
                 MockedStatic<AlertBox> alerts = mockStatic(AlertBox.class)) {
                AtomicReference<Consumer<Boolean>> completion = new AtomicReference<>();
                check.when(() -> ProxyCheckCommand.check(anyList(), any(), any())).thenAnswer(call -> {
                    completion.set(call.getArgument(2));
                    return true;
                });
                menu.loaded.getItems().add("192.0.2.1:8080");
                menu.assertEditingDisabled(false);
                menu.checkButton.fire();
                menu.assertEditingDisabled(true);
                assertNotNull(completion.get());
                completion.get().accept(false);
                menu.assertEditingDisabled(false);
                alerts.verify(() -> AlertBox.show(Alert.AlertType.INFORMATION, "Task Completed",
                        "Proxy Checker has finished checking your proxies!"));
            }
        });
    }

    @Test
    void fxmlBindsAllElevenMenuItems() throws Throwable {
        withMenu(menu -> {
            assertEquals(Set.of(OPEN, "All Proxies", "All Alive Proxies", "Elite Proxies", "Anonymous Proxies",
                    "Transparent Proxies", "Dead Proxies", CSV, PREFERENCES, ABOUT, "Quit"), menu.items.keySet());
            menu.items.forEach((name, item) -> assertNotNull(item.getOnAction(), name));
        });
    }

    @Test
    void consecutiveExportsDoNotReusePreviousFilter() throws Throwable {
        withMenu(menu -> {
            try (MockedStatic<ExportCommand> export = mockStatic(ExportCommand.class)) {
                menu.fire("Elite Proxies");
                export.verify(() -> ExportCommand.save(menu.table, ProxyStatus.ALIVE, ProxyAnonymity.ELITE));
                export.verifyNoMoreInteractions();
                export.clearInvocations();
                menu.fire("Dead Proxies");
                export.verify(() -> ExportCommand.save(menu.table, ProxyStatus.DEAD, null));
                export.verifyNoMoreInteractions();
            }
        });
    }

    // Mockito static mocks are thread-local. Create, use and close them on the JavaFX thread.
    private static void withMenu(Consumer<MainMenu> scenario) throws Throwable {
        FutureTask<Void> task = new FutureTask<>(() -> {
            scenario.accept(new MainMenu());
            return null;
        });
        Platform.runLater(task);
        try {
            task.get(30, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            throw e.getCause();
        }
    }

    private static final class MainMenu {
        final Map<String, MenuItem> items = new LinkedHashMap<>();
        final ListView<String> loaded;
        final TableView<Proxy> table;
        final Button checkButton;

        @SuppressWarnings("unchecked")
        MainMenu() throws IOException {
            FXMLLoader loader = new FXMLLoader(Resources.get(Resources.MAIN_VIEW));
            VBox root;
            try (MockedStatic<Settings> settings = mockStatic(Settings.class)) {
                settings.when(Settings::getConfig).thenReturn(new UserSettings());
                root = loader.load();
            }
            loaded = (ListView<String>) loader.getNamespace().get("loadedProxiesList");
            table = (TableView<Proxy>) loader.getNamespace().get("proxyTable");
            checkButton = (Button) loader.getNamespace().get("checkButton");
            MenuBar bar = (MenuBar) root.getChildren().stream().filter(MenuBar.class::isInstance)
                    .findFirst().orElseThrow();
            bar.getMenus().forEach(this::collect);
        }

        private void collect(Menu menu) {
            for (MenuItem item : menu.getItems()) {
                if (item instanceof Menu) {
                    collect((Menu) item);
                } else if (!(item instanceof SeparatorMenuItem)) {
                    assertNull(items.put(item.getText(), item), "Duplicate menu item: " + item.getText());
                }
            }
        }

        void fire(String label) {
            MenuItem item = items.get(label);
            assertNotNull(item, label);
            assertFalse(item.isDisable(), label);
            item.fire();
        }

        void assertEditingDisabled(boolean disabled) {
            assertEquals(disabled, items.get(OPEN).isDisable(), OPEN);
            assertEquals(disabled, items.get(PREFERENCES).isDisable(), PREFERENCES);
        }
    }
}
