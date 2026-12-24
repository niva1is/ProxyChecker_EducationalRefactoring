package co.proxychecker.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyAnonymity;
import co.proxychecker.components.entities.ProxyStatus;
import co.proxychecker.components.entities.ProxyType;

class ProgressReporterTest {

    @Test
    void describesWorkingProxies() {
        Proxy proxy = new Proxy("1.0.133.89:4153", ProxyType.SOCKS4)
                .setProxyStatus(ProxyStatus.ALIVE).setProxyAnonymity(ProxyAnonymity.ANONYMOUS)
                .setCountry("US").setResponseTimeMillis(812);
        assertEquals("[WORKING] 1.0.133.89:4153 socks4 anonymous US 812ms", ProgressReporter.describe(proxy));
    }

    @Test
    void describesDeadProxiesWithoutPasswords() {
        Proxy proxy = new Proxy("alice:secret@10.0.0.1:1080", ProxyType.SOCKS5)
                .setProxyStatus(ProxyStatus.DEAD).setFailureReason("auth failed");
        assertEquals("[DEAD] alice@10.0.0.1:1080 socks5 auth failed", ProgressReporter.describe(proxy));
    }

    private static Proxy workingProxy() {
        Proxy proxy = new Proxy("192.0.2.1:8080", ProxyType.HTTP);
        proxy.applySuccess(ProxyAnonymity.ELITE, "US", 42);
        return proxy;
    }

    @Test
    void omitsMissingAnonymity() {
        Proxy proxy = workingProxy().setProxyAnonymity(null);
        assertEquals("[WORKING] 192.0.2.1:8080 http US 42ms", ProgressReporter.describe(proxy));
    }

    @Test
    void omitsMissingCountry() {
        Proxy proxy = workingProxy().setCountry(null);
        assertEquals("[WORKING] 192.0.2.1:8080 http elite 42ms", ProgressReporter.describe(proxy));
    }

    @Test
    void omitsEmptyCountryWithoutExtraSpaces() {
        Proxy proxy = workingProxy().setCountry("");
        assertEquals("[WORKING] 192.0.2.1:8080 http elite 42ms", ProgressReporter.describe(proxy));
    }

    @Test
    void omitsNegativeResponseTime() {
        Proxy proxy = workingProxy().setResponseTimeMillis(-1);
        assertEquals("[WORKING] 192.0.2.1:8080 http elite US", ProgressReporter.describe(proxy));
    }

    @Test
    void displaysZeroMilliseconds() {
        Proxy proxy = workingProxy().setResponseTimeMillis(0);
        assertEquals("[WORKING] 192.0.2.1:8080 http elite US 0ms", ProgressReporter.describe(proxy));
    }

    @Test
    void displaysOneMillisecond() {
        Proxy proxy = workingProxy().setResponseTimeMillis(1);
        assertEquals("[WORKING] 192.0.2.1:8080 http elite US 1ms", ProgressReporter.describe(proxy));
    }

    @Test
    void usesFallbackWhenFailureReasonIsMissing() {
        Proxy proxy = new Proxy("192.0.2.1:8080", ProxyType.HTTP);
        proxy.applyFailure(null);
        assertEquals("[DEAD] 192.0.2.1:8080 http failed", ProgressReporter.describe(proxy));
    }

    @Test
    void hidesPreviousSuccessDetailsAfterFailure() {
        Proxy proxy = workingProxy();
        proxy.applyFailure("timeout");
        assertEquals("[DEAD] 192.0.2.1:8080 http timeout", ProgressReporter.describe(proxy));
    }

    @Test
    void countsBothResultsButOnlyOneWorkingProxy() {
        Proxy dead = new Proxy("192.0.2.2:8080", ProxyType.HTTP);
        dead.applyFailure("timeout");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            ProgressReporter reporter = new ProgressReporter(output, true, false, 2, 60_000);
            try {
                reporter.onChecked(workingProxy());
                reporter.onChecked(dead);
            } finally {
                reporter.finish();
            }
        }
        String progress = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(progress.contains("1/2 checked (50%), 1 working,"), progress);
        assertTrue(progress.contains("2/2 checked (100%), 1 working,"), progress);
    }
}
