package co.proxychecker.components.entities;

/** Check data retained by a proxy across successive checks. */
final class ProxyCheckResult {

    static final ProxyStatus DEFAULT_STATUS = ProxyStatus.DEAD;
    static final ProxyAnonymity DEFAULT_ANONYMITY = ProxyAnonymity.TRANSPARENT;
    static final long NO_RESPONSE_TIME = -1;

    private ProxyStatus status = DEFAULT_STATUS;
    private ProxyAnonymity anonymity = DEFAULT_ANONYMITY;
    private String country;
    private String responseTime;
    private long responseTimeMillis = NO_RESPONSE_TIME;
    private String failureReason;

    ProxyStatus getStatus() {
        return status;
    }

    void setStatus(ProxyStatus status) {
        this.status = status;
    }

    ProxyAnonymity getAnonymity() {
        return anonymity;
    }

    void setAnonymity(ProxyAnonymity anonymity) {
        this.anonymity = anonymity;
    }

    String getCountry() {
        return country;
    }

    void setCountry(String country) {
        this.country = country;
    }

    String getResponseTime() {
        return responseTime;
    }

    void setResponseTime(String responseTime) {
        this.responseTime = responseTime;
    }

    long getResponseTimeMillis() {
        return responseTimeMillis;
    }

    void setResponseTimeMillis(long millis) {
        responseTimeMillis = millis;
        responseTime = millis < 0 ? null : millis + " (ms)";
    }

    String getFailureReason() {
        return failureReason;
    }

    void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }
}
