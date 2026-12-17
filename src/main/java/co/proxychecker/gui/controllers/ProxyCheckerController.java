package co.proxychecker.gui.controllers;

import java.net.URL;
import java.util.ArrayList;
import java.util.ResourceBundle;

import javafx.collections.ListChangeListener;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.TransferMode;

import co.proxychecker.commands.ExportCommand;
import co.proxychecker.commands.LoadCommand;
import co.proxychecker.commands.ProxyCheckCommand;
import co.proxychecker.components.Settings;
import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyAnonymity;
import co.proxychecker.components.entities.ProxyStatus;
import co.proxychecker.gui.AlertBox;
import co.proxychecker.gui.Resources;
import co.proxychecker.gui.Window;
import co.proxychecker.gui.events.ProxyCheckerKeyEvent;

/**
 * Controller for ProxyChecker.fxml, the main window.
 */
public class ProxyCheckerController implements Initializable {

    @FXML
    private TextField inputField;
    @FXML
    private Button checkButton;

    @FXML
    private TableView<Proxy> proxyTable;
    @FXML
    private ListView<String> loadedProxiesList;

    @FXML
    private Label loadedProxiesLabel;
    @FXML
    private Label checkedProxiesLabel;
    @FXML
    private Label workingProxiesLabel;
    @FXML
    private Label ipAddressLabel;

    @FXML
    private ProgressBar progressBar;

    @FXML
    private MenuItem openFileItem;
    @FXML
    private MenuItem preferencesItem;

    private ProxyResultsView resultsView;

    @Override
    public void initialize(URL location, ResourceBundle resourceBundle) {
        ipAddressLabel.setText(Settings.getConfig().getIp());

        ProxyCheckerKeyEvent keyHandler = new ProxyCheckerKeyEvent();
        loadedProxiesList.setOnKeyPressed(keyHandler);
        proxyTable.setOnKeyPressed(keyHandler);

        resultsView = new ProxyResultsView(proxyTable, checkedProxiesLabel, workingProxiesLabel, progressBar);

        // allow drag and drop of files into the loaded proxies list
        loadedProxiesList.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles() && !ProxyCheckCommand.isRunning()) {
                event.acceptTransferModes(TransferMode.COPY_OR_MOVE);
            }
            event.consume();
        });
        loadedProxiesList.setOnDragDropped(event -> {
            boolean loaded = false;
            if (event.getDragboard().hasFiles() && !ProxyCheckCommand.isRunning()) {
                LoadCommand.file(loadedProxiesList, event.getDragboard().getFiles());
                loaded = true;
            }
            event.setDropCompleted(loaded);
            event.consume();
        });

        loadedProxiesList.getItems().addListener((ListChangeListener<String>) change ->
                loadedProxiesLabel.setText("Loaded Proxies: " + loadedProxiesList.getItems().size()));
    }

    /**
     * Executed when the enter key is pressed in the input field.
     */
    @FXML
    private void onInputAction() {
        String input = inputField.getText();
        if (!input.isEmpty() && !ProxyCheckCommand.isRunning()) {
            LoadCommand.string(input, loadedProxiesList);
        }
        inputField.clear();
    }

    /**
     * Executed when the check button is clicked: starts a check, or stops the running one.
     */
    @FXML
    private void onCheckAction() {
        if (ProxyCheckCommand.isRunning()) {
            ProxyCheckCommand.stop();
            checkButton.setText("Stopping…");
            checkButton.setDisable(true); // re-enabled once the check has wound down
            return;
        }
        if (loadedProxiesList.getItems().isEmpty()) {
            AlertBox.show(Alert.AlertType.INFORMATION, "No Loaded Proxies",
                    "There are no proxies to check! To check a proxy you must load at least one first.");
            return;
        }
        resultsView.start(loadedProxiesList.getItems().size());
        setChecking(true);
        if (!ProxyCheckCommand.check(new ArrayList<>(loadedProxiesList.getItems()),
                resultsView::addChecked, this::onCheckCompleted)) {
            setChecking(false);
        }
    }

    /**
     * Switches the window between idle and checking: while checking, the Check button becomes Stop and
     * everything that would change the proxy list or the settings in use is disabled.
     */
    private void setChecking(boolean checking) {
        checkButton.setText(checking ? "Stop" : "Check");
        checkButton.setDisable(false);
        inputField.setDisable(checking);
        openFileItem.setDisable(checking);
        preferencesItem.setDisable(checking);
        loadedProxiesList.setDisable(checking); // also blocks Delete and drag and drop
    }

    private void onCheckCompleted(boolean stopped) {
        setChecking(false);
        resultsView.finish(stopped);
        if (!stopped) {
            AlertBox.show(Alert.AlertType.INFORMATION, "Task Completed",
                    "Proxy Checker has finished checking your proxies!");
        }
    }

    /**
     * Handles clicks on the menu items, identified by their id.
     */
    @FXML
    private void onMenuItemAction(ActionEvent event) {
        if (!(event.getSource() instanceof MenuItem)) {
            return;
        }
        String itemId = ((MenuItem) event.getSource()).getId();
        switch (itemId) {
            case "open_file":
                if (!ProxyCheckCommand.isRunning()) {
                    LoadCommand.file(loadedProxiesList, null);
                }
                break;
            case "export_all":
                ExportCommand.save(loadedProxiesList);
                break;
            case "export_all_alive":
                ExportCommand.save(proxyTable, ProxyStatus.ALIVE, null);
                break;
            case "export_alive_elite":
                ExportCommand.save(proxyTable, ProxyStatus.ALIVE, ProxyAnonymity.ELITE);
                break;
            case "export_alive_anonymous":
                ExportCommand.save(proxyTable, ProxyStatus.ALIVE, ProxyAnonymity.ANONYMOUS);
                break;
            case "export_alive_transparent":
                ExportCommand.save(proxyTable, ProxyStatus.ALIVE, ProxyAnonymity.TRANSPARENT);
                break;
            case "export_all_dead":
                ExportCommand.save(proxyTable, ProxyStatus.DEAD, null);
                break;
            case "export_table":
                ExportCommand.save(proxyTable);
                break;
            case "preferences":
                Window.show("Preferences", Resources.SETTINGS_VIEW);
                break;
            case "about":
                Window.show("About", Resources.ABOUT_VIEW);
                break;
            case "quit":
                ProxyCheckCommand.stop();
                System.exit(0);
                break;
            default:
                break;
        }
    }
}
