package co.proxychecker.cli;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyAnonymity;
import co.proxychecker.components.entities.ProxyStatus;

/** Summarizes an ordered check result for CLI output. */
final class CheckSummary {

    private final List<Proxy> output = new ArrayList<>();
    private final Map<ProxyAnonymity, Integer> byAnonymity = new EnumMap<>(ProxyAnonymity.class);
    private final Map<String, Integer> deadReasons = new LinkedHashMap<>();
    private int working;

    private CheckSummary() {
    }

    static CheckSummary from(List<Proxy> orderedResults, boolean onlyWorking) {
        CheckSummary summary = new CheckSummary();
        for (Proxy proxy : orderedResults) {
            boolean alive = proxy.getProxyStatus() == ProxyStatus.ALIVE;
            if (alive) {
                summary.working++;
                ProxyAnonymity anonymity = proxy.getProxyAnonymity();
                if (anonymity != null) {
                    summary.byAnonymity.merge(anonymity, 1, Integer::sum);
                }
            } else {
                String reason = proxy.getFailureReason() == null ? "failed" : proxy.getFailureReason();
                summary.deadReasons.merge(reason, 1, Integer::sum);
            }
            if (alive || !onlyWorking) {
                summary.output.add(proxy);
            }
        }
        return summary;
    }

    List<Proxy> output() {
        return output;
    }

    int working() {
        return working;
    }

    int working(ProxyAnonymity anonymity) {
        return byAnonymity.getOrDefault(anonymity, 0);
    }

    String deadReasonLine() {
        if (deadReasons.isEmpty()) {
            return "";
        }
        List<Map.Entry<String, Integer>> reasons = new ArrayList<>(deadReasons.entrySet());
        reasons.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        StringJoiner line = new StringJoiner(", ", "Dead: ", "");
        for (Map.Entry<String, Integer> reason : reasons) {
            line.add(reason.getValue() + " " + reason.getKey());
        }
        return line.toString();
    }
}
