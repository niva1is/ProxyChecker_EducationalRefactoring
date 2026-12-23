package co.proxychecker.core;

import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyAnonymity;
import co.proxychecker.components.entities.ProxyStatus;

/** Selects proxies for export by status and, optionally, anonymity. */
public final class ExportFilter {

    private final ProxyStatus status;
    private final ProxyAnonymity anonymity;

    public ExportFilter(ProxyStatus status, ProxyAnonymity anonymity) {
        this.status = status;
        this.anonymity = anonymity;
    }

    public static ExportFilter anyAnonymity(ProxyStatus status) {
        return new ExportFilter(status, null);
    }

    public boolean matches(Proxy proxy) {
        return proxy.getProxyStatus() == status
                && (anonymity == null || proxy.getProxyAnonymity() == anonymity);
    }
}
