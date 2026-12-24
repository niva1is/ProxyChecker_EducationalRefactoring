package co.proxychecker.components.net;

import java.net.InetSocketAddress;
import java.net.URI;

/** Keeps the destination host unresolved until the connection method is known. */
final class DestinationAddress {

    private static final int DEFAULT_HTTP_PORT = 80;

    private final String host;
    private final int port;

    DestinationAddress(String host, int port) {
        this.host = host;
        this.port = port;
    }

    static DestinationAddress fromHttpUri(URI uri) {
        if (!"http".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("Only http:// URIs are supported: " + uri);
        }
        return new DestinationAddress(uri.getHost(), uri.getPort() == -1 ? DEFAULT_HTTP_PORT : uri.getPort());
    }

    String getHost() {
        return host;
    }

    int getPort() {
        return port;
    }

    InetSocketAddress toSocketAddress() {
        return new InetSocketAddress(host, port);
    }

    String hostHeader() {
        return port == DEFAULT_HTTP_PORT ? host : host + ":" + port;
    }
}
