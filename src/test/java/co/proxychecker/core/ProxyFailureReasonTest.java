package co.proxychecker.core;

import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import co.proxychecker.components.net.Cancellation;
import co.proxychecker.components.net.ProxyFailure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ProxyFailureReasonTest {

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("failures")
    void describesFailure(String scenario, Throwable cause, String expected) {
        assertEquals(expected, ProxyCheckService.describe(cause));
    }

    private static Stream<Arguments> failures() {
        return Stream.of(
                Arguments.of("cancelled", new Cancellation.CancelledException(), "stopped"),
                Arguments.of("socket timeout", new SocketTimeoutException(), "timeout"),
                Arguments.of("unknown host", new UnknownHostException("reset"), "unknown host"),
                Arguments.of("no route before socket reset", new NoRouteToHostException("RESET"), "no route to host"),
                Arguments.of("connect timeout ignores case", new ConnectException("Connection TIMED OUT"), "timeout"),
                Arguments.of("connect refusal before socket reset", new ConnectException("RESET"), "connection refused"),
                Arguments.of("connect failure without message", new ConnectException(), "connection refused"),
                Arguments.of("end of stream", new EOFException("timed out"), "connection closed"),
                Arguments.of("socket reset ignores case", new SocketException("Connection RESET"), "connection reset"),
                Arguments.of("other socket failure", new SocketException("timed out"), "network error"),
                Arguments.of("socket failure without message", new SocketException(), "network error"),
                Arguments.of("invalid argument", new IllegalArgumentException(), "invalid proxy"),
                Arguments.of("fallback uses simple type name", new IOException("connection reset"), "error: IOException")
        );
    }

    @Test
    void usesProxyFailureReasonExactlyOnce() {
        ProxyFailure failure = mock(ProxyFailure.class);
        when(failure.getReason()).thenReturn(ProxyFailure.BAD_API_RESPONSE);

        assertEquals(ProxyFailure.BAD_API_RESPONSE, ProxyCheckService.describe(failure));

        verify(failure).getReason();
        verifyNoMoreInteractions(failure);
    }
}
