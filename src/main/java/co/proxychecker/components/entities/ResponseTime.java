package co.proxychecker.components.entities;

/** A response time in milliseconds. Negative values indicate a missing measurement. */
final class ResponseTime {

    static final ResponseTime UNAVAILABLE = new ResponseTime(-1);

    private final long millis;

    ResponseTime(long millis) {
        this.millis = millis;
    }

    long toMillis() {
        return millis;
    }

    String displayText() {
        return format(" (ms)");
    }

    String compactText() {
        return format("ms");
    }

    private String format(String suffix) {
        return millis < 0 ? null : millis + suffix;
    }
}
