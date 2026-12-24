package co.proxychecker.components.entities;

/** Immutable credentials for a single proxy. An empty password is valid. */
public final class ProxyCredentials {

    static final ProxyCredentials NONE = new ProxyCredentials(null, null);

    private final String username;
    private final String password;

    public ProxyCredentials(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public boolean isPresent() {
        return username != null;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String passwordOrEmpty() {
        return password == null ? "" : password;
    }
}
