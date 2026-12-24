package co.proxychecker.components.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import co.proxychecker.components.entities.Proxy;

/**
 * Minimal HTTP/1.1 GET client that can tunnel through HTTP, SOCKS4/4a and SOCKS5 proxies.
 * <p>
 * Every request uses its own socket and proxy settings, so it is safe to use from many threads at once.
 * Each read is bounded by the timeout and the whole request by twice the timeout, so a slow or
 * misbehaving proxy can't hold a worker thread forever. Response bodies are limited in size.
 */
public final class ProxyHttpClient {

    public static final int MAX_BODY_BYTES = HttpResponseReader.MAX_BODY_BYTES;

    private final int timeoutMillis;

    /**
     * An HTTP response.
     */
    public static final class Response {
        private final int status;
        private final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }

        public int getStatus() {
            return status;
        }

        public String getBody() {
            return body;
        }
    }

    public ProxyHttpClient(int timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
    }

    /**
     * Sends a GET request for an {@code http://} URI.
     *
     * @param uri     the target URI
     * @param proxy   the proxy to tunnel through, or null for a direct connection
     * @param headers additional request headers
     */
    public Response get(URI uri, Proxy proxy, Map<String, String> headers) throws IOException {
        if (!"http".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("Only http:// URIs are supported: " + uri);
        }
        String host = uri.getHost();
        int port = uri.getPort() == -1 ? 80 : uri.getPort();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(2L * timeoutMillis);

        Cancellation cancellation = Cancellation.current();
        try (Socket socket = new Socket()) {
            if (cancellation != null) {
                cancellation.register(socket);
            }
            try {
                return exchange(socket, uri, host, port, proxy, headers, deadline);
            } catch (IOException e) {
                if (cancellation != null && cancellation.isCancelled()) {
                    throw new Cancellation.CancelledException();
                }
                throw e;
            } finally {
                if (cancellation != null) {
                    cancellation.unregister(socket);
                }
            }
        }
    }

    private Response exchange(Socket socket, URI uri, String host, int port, Proxy proxy,
                              Map<String, String> headers, long deadline) throws IOException {
        socket.setSoTimeout(timeoutMillis);
        InetSocketAddress endpoint = proxy == null
                ? new InetSocketAddress(host, port)
                : new InetSocketAddress(proxy.getIp(), proxy.getPort());
        if (endpoint.isUnresolved()) {
            throw new UnknownHostException(endpoint.getHostString());
        }
        socket.connect(endpoint, timeoutMillis);

        InputStream in = new BufferedInputStream(new DeadlineInputStream(socket.getInputStream(), deadline));
        OutputStream out = new BufferedOutputStream(socket.getOutputStream());

        String requestTarget = originForm(uri);
        StringBuilder extraHeaders = new StringBuilder();
        if (proxy != null) {
            switch (proxy.getProxyType()) {
                case HTTP:
                    requestTarget = "http://" + hostHeader(host, port) + requestTarget;
                    if (proxy.hasCredentials()) {
                        extraHeaders.append("Proxy-Authorization: ")
                                .append(basicAuth(proxy.getUsername(), proxy.getPassword())).append("\r\n");
                    }
                    break;
                case SOCKS4:
                    Socks.connect4(in, out, host, port, proxy.getUsername());
                    break;
                case SOCKS5:
                    Socks.connect5(in, out, host, port, proxy.getUsername(), proxy.getPassword());
                    break;
                default:
                    throw new IllegalArgumentException("Unsupported proxy type " + proxy.getProxyType());
            }
        }

        StringBuilder request = new StringBuilder();
        request.append("GET ").append(requestTarget).append(" HTTP/1.1\r\n");
        request.append("Host: ").append(hostHeader(host, port)).append("\r\n");
        for (Map.Entry<String, String> header : headers.entrySet()) {
            request.append(header.getKey()).append(": ").append(header.getValue()).append("\r\n");
        }
        request.append(extraHeaders);
        request.append("Accept: application/json\r\n");
        request.append("Connection: close\r\n\r\n");
        out.write(request.toString().getBytes(StandardCharsets.ISO_8859_1));
        out.flush();

        return readResponse(in);
    }

    /**
     * @return the value of a Basic {@code Proxy-Authorization} header
     */
    public static String basicAuth(String username, String password) {
        String credentials = username + ":" + (password == null ? "" : password);
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private static String originForm(URI uri) {
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
    }

    private static String hostHeader(String host, int port) {
        return port == 80 ? host : host + ":" + port;
    }

    static Response readResponse(InputStream in) throws IOException {
        return HttpResponseReader.readResponse(in);
    }

    /**
     * Fails reads once the overall request deadline has passed.
     */
    private static final class DeadlineInputStream extends FilterInputStream {
        private final long deadline;

        DeadlineInputStream(InputStream in, long deadline) {
            super(in);
            this.deadline = deadline;
        }

        private void check() throws SocketTimeoutException {
            if (System.nanoTime() - deadline > 0) {
                throw new SocketTimeoutException("Request took too long");
            }
        }

        @Override
        public int read() throws IOException {
            check();
            return super.read();
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            check();
            return super.read(b, off, len);
        }
    }
}
