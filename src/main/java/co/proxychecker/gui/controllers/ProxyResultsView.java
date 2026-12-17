package co.proxychecker.gui.controllers;

import java.util.List;

import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableView;

import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyStatus;

/** Displays the table and progress of one check in the main window. */
final class ProxyResultsView {

    private final TableView<Proxy> table;
    private final Label checkedLabel;
    private final Label workingLabel;
    private final ProgressBar progressBar;

    private int total;
    private int working;

    ProxyResultsView(TableView<Proxy> table, Label checkedLabel, Label workingLabel, ProgressBar progressBar) {
        this.table = table;
        this.checkedLabel = checkedLabel;
        this.workingLabel = workingLabel;
        this.progressBar = progressBar;
        table.setRowFactory(view -> new ProxyResultRow());
    }

    void start(int total) {
        this.total = total;
        working = 0;
        progressBar.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
        workingLabel.setText("Working Proxies: 0");
        checkedLabel.setText("Checked Proxies: 0");
        table.getItems().clear();
    }

    void addChecked(List<Proxy> proxies) {
        table.getItems().addAll(proxies);
        for (Proxy proxy : proxies) {
            if (proxy.getProxyStatus() == ProxyStatus.ALIVE) {
                working++;
            }
        }
        int checked = table.getItems().size();
        checkedLabel.setText("Checked Proxies: " + checked);
        workingLabel.setText("Working Proxies: " + working);
        progressBar.setProgress((double) checked / total);
    }

    void finish(boolean stopped) {
        if (stopped) {
            int checked = table.getItems().size();
            progressBar.setProgress((double) checked / total);
            checkedLabel.setText("Checked Proxies: " + checked + " of " + total + " (stopped, "
                    + (total - checked) + " not checked)");
        } else {
            progressBar.setProgress(0);
        }
    }
}
