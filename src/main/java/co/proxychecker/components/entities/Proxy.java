package co.proxychecker.components.entities;

/**
 * A single proxy and the result of checking it.
 * <p>
 * Accepted formats: {@code host:port}, {@code user:pass@host:port} and {@code host:port:user:pass}.
 */
public class Proxy {

    private static final int MIN_PORT = 1;
    private static final int MAX_PORT = 65535;

    private final String spec;
    private final String ip;
    private final int port;
    private final String username;
    private final String password;

    private ProxyType type;
    private ProxyCheckResult checkResult;

    /**
     * Parsed parts of a proxy string.
     */
    private static final class Parts {
        final String host;
        final int port;
        final String username;
        final String password;

        Parts(String host, int port, String username, String password) {
            this.host = host;
            this.port = port;
            this.username = username;
            this.password = password;
        }
    }

    /**
     * Creates a proxy from a string in one of the accepted formats.
     *
     * @param spec proxy string, see {@link #isValidFormat(String)}
     * @param type the proxy protocol
     * @throws IllegalArgumentException if the string is not a valid proxy
     */
    public Proxy(String spec, ProxyType type) {
        Parts parts = parse(spec);
        if (parts == null) {
            throw new IllegalArgumentException("Invalid proxy format, expected host:port, user:pass@host:port "
                    + "or host:port:user:pass");
        }
        this.spec = spec.trim();
        this.ip = parts.host;
        this.port = parts.port;
        this.username = parts.username;
        this.password = parts.password;
        this.type = type;
    }

    /**
     * Determines whether a string is a valid proxy: {@code host:port}, {@code user:pass@host:port} or
     * {@code host:port:user:pass}, with a non empty host and user name and a port between 1 and 65535.
     * Surrounding whitespace is ignored. Passwords may contain ':' (and '@' in the second format).
     */
    public static boolean isValidFormat(String spec) {
        return parse(spec) != null;
    }

    private static Parts parse(String spec) {
        if (spec == null) {
            return null;
        }
        String value = spec.trim();
        int at = value.lastIndexOf('@');
        if (at >= 0) { // user:pass@host:port
            String credentials = value.substring(0, at);
            int colon = credentials.indexOf(':');
            if (colon <= 0) {
                return null;
            }
            String[] hostPort = value.substring(at + 1).split(":", -1);
            if (hostPort.length != 2) {
                return null;
            }
            return parts(hostPort[0], hostPort[1], credentials.substring(0, colon), credentials.substring(colon + 1));
        }
        String[] fields = value.split(":", 4);
        if (fields.length == 2) { // host:port
            return parts(fields[0], fields[1], null, null);
        }
        if (fields.length == 4 && !fields[2].isEmpty()) { // host:port:user:pass
            return parts(fields[0], fields[1], fields[2], fields[3]);
        }
        return null;
    }

    private static Parts parts(String host, String portText, String username, String password) {
        String trimmedHost = host.trim();
        try {
            int port = Integer.parseInt(portText.trim());
            if (trimmedHost.isEmpty() || trimmedHost.contains(" ") || port < MIN_PORT || port > MAX_PORT) {
                return null;
            }
            return new Parts(trimmedHost, port, username, password);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * @return the proxy exactly as it was loaded (including credentials, if any)
     */
    public String getSpec() {
        return spec;
    }

    public String getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }

    /**
     * @return the user name, or null if the proxy has no credentials
     */
    public String getUsername() {
        return username;
    }

    /**
     * @return the password, or null if the proxy has no credentials
     */
    public String getPassword() {
        return password;
    }

    public boolean hasCredentials() {
        return username != null;
    }

    // Reading an unchecked proxy must not create a result.
    private ProxyCheckResult resultForUpdate() {
        if (checkResult == null) {
            checkResult = new ProxyCheckResult();
        }
        return checkResult;
    }

    public String getCountry() {
        return checkResult == null ? null : checkResult.getCountry();
    }

    public Proxy setCountry(String country) {
        resultForUpdate().setCountry(country);
        return this;
    }

    /**
     * @return the last recorded response time such as "120 (ms)", or null if unavailable
     */
    public String getResponseTime() {
        return checkResult == null ? null : checkResult.getResponseTime();
    }

    public Proxy setResponseTime(String responseTime) {
        resultForUpdate().setResponseTime(responseTime);
        return this;
    }

    /**
     * @return the last recorded response time in milliseconds, or -1 before any measurement
     */
    public long getResponseTimeMillis() {
        return checkResult == null ? ProxyCheckResult.NO_RESPONSE_TIME : checkResult.getResponseTimeMillis();
    }

    /**
     * Sets the response time (also the display value returned by {@link #getResponseTime()}).
     */
    public Proxy setResponseTimeMillis(long millis) {
        resultForUpdate().setResponseTimeMillis(millis);
        return this;
    }

    /**
     * @return why the proxy is dead (e.g. "timeout", "connection refused"), or null if it works
     */
    public String getFailureReason() {
        return checkResult == null ? null : checkResult.getFailureReason();
    }

    public Proxy setFailureReason(String failureReason) {
        resultForUpdate().setFailureReason(failureReason);
        return this;
    }

    public ProxyType getProxyType() {
        return type;
    }

    public Proxy setProxyType(ProxyType type) {
        this.type = type;
        return this;
    }

    public ProxyStatus getProxyStatus() {
        return checkResult == null ? ProxyCheckResult.DEFAULT_STATUS : checkResult.getStatus();
    }

    public Proxy setProxyStatus(ProxyStatus status) {
        resultForUpdate().setStatus(status);
        return this;
    }

    /**
     * @return TRANSPARENT before checking, the reported level on success, or null after failure
     */
    public ProxyAnonymity getProxyAnonymity() {
        return checkResult == null ? ProxyCheckResult.DEFAULT_ANONYMITY : checkResult.getAnonymity();
    }

    public Proxy setProxyAnonymity(ProxyAnonymity anonymity) {
        resultForUpdate().setAnonymity(anonymity);
        return this;
    }

    /**
     * @return {@code host:port}, never including credentials (safe for logs)
     */
    @Override
    public String toString() {
        return ip + ":" + port;
    }
}
