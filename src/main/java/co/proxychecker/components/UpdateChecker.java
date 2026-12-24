package co.proxychecker.components;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Checks the GitHub repository for a newer release of the application.
 */
public class UpdateChecker {

    private static final Logger LOG = Logger.getLogger(UpdateChecker.class.getName());
    private static final int TIMEOUT_MILLIS = 5000;
    private static final String TAG_PATH = "/releases/tag/";

    private String repoVersion;

    /**
     * Checks whether a newer version is available. Never throws: any network or parsing problem
     * simply means no update is reported.
     */
    public boolean isUpdateAvailable() {
        try {
            return compareVersions(getRepoVersion(), Settings.getApplicationVersion()) > 0;
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.INFO, "Unable to check for updates", e);
            return false;
        }
    }

    /**
     * Gets the latest version tagged on the repository by resolving the redirect of the
     * {@code releases/latest} page, using a HEAD request with timeouts so start up can never hang.
     */
    public String getRepoVersion() throws IOException {
        if (repoVersion == null) {
            HttpURLConnection connection = (HttpURLConnection)
                    new URL(Settings.getApplicationRepo() + "releases/latest").openConnection();
            try {
                connection.setRequestMethod("HEAD");
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(TIMEOUT_MILLIS);
                connection.setReadTimeout(TIMEOUT_MILLIS);
                connection.getResponseCode();
                repoVersion = extractTag(connection.getHeaderField("Location"));
            } finally {
                connection.disconnect();
            }
        }
        return repoVersion;
    }

    static String extractTag(String location) throws IOException {
        if (location == null || !location.contains(TAG_PATH)) {
            throw new IOException("Unexpected releases/latest redirect: " + location);
        }
        String tag = location.substring(location.lastIndexOf(TAG_PATH) + TAG_PATH.length());
        int end = tag.indexOf('?');
        return end >= 0 ? tag.substring(0, end) : tag;
    }

    static int compareVersions(String a, String b) {
        return VersionComparator.compare(a, b);
    }
}
