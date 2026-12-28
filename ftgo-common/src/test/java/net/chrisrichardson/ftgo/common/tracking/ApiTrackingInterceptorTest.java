package net.chrisrichardson.ftgo.common.tracking;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class ApiTrackingInterceptorTest {

  private List<ApiRequestLog> savedLogs;
  private ApiTrackingInterceptor interceptor;

  @Before
  public void setUp() {
    savedLogs = new ArrayList<>();
    ApiRequestLogRepository stubRepo = (ApiRequestLogRepository) Proxy.newProxyInstance(
            ApiRequestLogRepository.class.getClassLoader(),
            new Class<?>[]{ApiRequestLogRepository.class},
            (proxy, method, args) -> {
              if ("save".equals(method.getName()) && args != null && args.length == 1) {
                ApiRequestLog entry = (ApiRequestLog) args[0];
                savedLogs.add(entry);
                return entry;
              }
              return null;
            });
    interceptor = new ApiTrackingInterceptor(stubRepo);
  }

  @After
  public void tearDown() {
    MDC.clear();
  }

  @Test
  public void shouldPreserveValidCorrelationId() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/orders");
    request.addHeader("X-Correlation-ID", "req-abc_123.456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    interceptor.preHandle(request, response, new Object());
    assertEquals("req-abc_123.456", response.getHeader("X-Correlation-ID"));
    assertEquals("req-abc_123.456", MDC.get("correlationId"));

    interceptor.afterCompletion(request, response, new Object(), null);
    assertEquals(1, savedLogs.size());
    assertEquals("req-abc_123.456", savedLogs.get(0).getCorrelationId());
    assertNull(MDC.get("correlationId"));
  }

  @Test
  public void shouldRejectCorrelationIdWithNewlinesAndControlChars() {
    String malicious = "abc\r\n[forged] POST /admin 200";
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/orders");
    request.addHeader("X-Correlation-ID", malicious);
    MockHttpServletResponse response = new MockHttpServletResponse();

    interceptor.preHandle(request, response, new Object());

    String assigned = response.getHeader("X-Correlation-ID");
    assertNotNull(assigned);
    assertNotEquals(malicious, assigned);
    UUID.fromString(assigned);
    assertEquals(assigned, MDC.get("correlationId"));

    interceptor.afterCompletion(request, response, new Object(), null);
    assertEquals(1, savedLogs.size());
    assertEquals(assigned, savedLogs.get(0).getCorrelationId());
  }

  @Test
  public void shouldRejectOverlongCorrelationId() {
    String overlong = String.join("", Collections.nCopies(300, "a"));
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/orders");
    request.addHeader("X-Correlation-ID", overlong);
    MockHttpServletResponse response = new MockHttpServletResponse();

    interceptor.preHandle(request, response, new Object());

    String assigned = response.getHeader("X-Correlation-ID");
    assertNotNull(assigned);
    assertNotEquals(overlong, assigned);
    UUID.fromString(assigned);
    assertEquals(assigned, MDC.get("correlationId"));

    interceptor.afterCompletion(request, response, new Object(), null);
    assertEquals(1, savedLogs.size());
    assertEquals(assigned, savedLogs.get(0).getCorrelationId());
  }
}
