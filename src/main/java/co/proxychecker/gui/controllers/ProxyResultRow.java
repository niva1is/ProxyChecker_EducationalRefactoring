package co.proxychecker.gui.controllers;

import javafx.scene.control.TableRow;

import co.proxychecker.components.Settings;
import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyStatus;

/** A results row that uses the configured colors for working proxies. */
final class ProxyResultRow extends TableRow<Proxy> {

    @Override
    protected void updateItem(Proxy proxy, boolean empty) {
        super.updateItem(proxy, empty);
        String color = (empty || proxy == null || proxy.getProxyStatus() == ProxyStatus.DEAD)
                ? null
                : Settings.getConfig().getColor(proxy.getProxyAnonymity());
        setStyle(color == null ? "" : "-fx-background-color: " + color + ";");
    }
}
