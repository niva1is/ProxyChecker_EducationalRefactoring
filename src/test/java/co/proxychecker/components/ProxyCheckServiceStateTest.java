package co.proxychecker.components;

import co.proxychecker.components.entities.Proxy;
import co.proxychecker.components.entities.ProxyAnonymity;
import co.proxychecker.components.entities.ProxyStatus;
import co.proxychecker.components.entities.ProxyType;
import co.proxychecker.core.ProxyCheckService;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ProxyCheckServiceStateTest {
    private final Proxy proxy = new Proxy("example.test:3128", ProxyType.HTTP);
    private final RequestAPI api = mock(RequestAPI.class);

    @Test
    void successfulCheckSetsResultAndRequestsSameProxyOnce() throws Exception {
        when(api.request(same(proxy))).thenReturn(result(ProxyAnonymity.ELITE, "US", 27));

        ProxyCheckService.testProxy(proxy, api);

        assertEquals(ProxyStatus.ALIVE, proxy.getProxyStatus());
        assertEquals(ProxyAnonymity.ELITE, proxy.getProxyAnonymity());
        assertEquals("US", proxy.getCountry());
        assertEquals(27L, proxy.getResponseTimeMillis());
        assertEquals("27 (ms)", proxy.getResponseTime());
        verify(api).request(same(proxy));
        verifyNoMoreInteractions(api);
    }

    @Test
    void successfulResponseWithoutCountryClearsPreviousCountry() throws Exception {
        proxy.setCountry("US");
        when(api.request(same(proxy))).thenReturn(result(ProxyAnonymity.ELITE, null, 27));

        ProxyCheckService.testProxy(proxy, api);

        assertEquals(ProxyStatus.ALIVE, proxy.getProxyStatus());
        assertNull(proxy.getCountry());
    }

    @Test
    void zeroMillisIsDisplayed() throws Exception {
        when(api.request(same(proxy))).thenReturn(result(ProxyAnonymity.ELITE, "US", 0));

        ProxyCheckService.testProxy(proxy, api);

        assertEquals(0L, proxy.getResponseTimeMillis());
        assertEquals("0 (ms)", proxy.getResponseTime());
    }

    @Test
    void successAfterTimeoutClearsFailureReason() throws Exception {
        when(api.request(same(proxy)))
                .thenThrow(new SocketTimeoutException())
                .thenReturn(result(ProxyAnonymity.ELITE, "US", 27));

        ProxyCheckService.testProxy(proxy, api);
        assertEquals("timeout", proxy.getFailureReason());

        ProxyCheckService.testProxy(proxy, api);
        assertEquals(ProxyStatus.ALIVE, proxy.getProxyStatus());
        assertNull(proxy.getFailureReason());
    }

    @Test
    void responseWithoutAnonymityMarksProxyDead() throws Exception {
        when(api.request(same(proxy))).thenReturn(result(null, "US", 27));

        ProxyCheckService.testProxy(proxy, api);

        assertEquals(ProxyStatus.DEAD, proxy.getProxyStatus());
        assertNull(proxy.getProxyAnonymity());
        assertEquals("bad API response", proxy.getFailureReason());
    }

    @Test
    void timeoutMarksProxyDead() throws Exception {
        when(api.request(same(proxy))).thenThrow(new SocketTimeoutException());

        ProxyCheckService.testProxy(proxy, api);

        assertEquals(ProxyStatus.DEAD, proxy.getProxyStatus());
        assertNull(proxy.getProxyAnonymity());
        assertEquals("timeout", proxy.getFailureReason());
    }

    @Test
    void illegalArgumentMarksProxyDead() throws Exception {
        when(api.request(same(proxy))).thenThrow(new IllegalArgumentException());

        ProxyCheckService.testProxy(proxy, api);

        assertEquals(ProxyStatus.DEAD, proxy.getProxyStatus());
        assertNull(proxy.getProxyAnonymity());
        assertEquals("invalid proxy", proxy.getFailureReason());
    }

    @Test
    void timeoutAfterSuccessKeepsPreviousCountryAndTime() throws Exception {
        when(api.request(same(proxy)))
                .thenReturn(result(ProxyAnonymity.ELITE, "US", 27))
                .thenThrow(new SocketTimeoutException());

        ProxyCheckService.testProxy(proxy, api);
        assertEquals(ProxyStatus.ALIVE, proxy.getProxyStatus());

        ProxyCheckService.testProxy(proxy, api);
        assertEquals(ProxyStatus.DEAD, proxy.getProxyStatus());
        assertNull(proxy.getProxyAnonymity());
        assertEquals("timeout", proxy.getFailureReason());
        assertEquals("US", proxy.getCountry());
        assertEquals(27L, proxy.getResponseTimeMillis());
        assertEquals("27 (ms)", proxy.getResponseTime());
    }

    private static RequestAPI.Result result(ProxyAnonymity anonymity, String country, long millis) {
        RequestAPI.Response response = new RequestAPI.Response();
        response.anonymity = anonymity;
        response.country = country;
        return new RequestAPI.Result(response, millis);
    }
}