package net.chrisrichardson.ftgo.common.tracking;

import org.junit.After;
import org.junit.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

public class ApiTrackingInterceptorTest {

  private final ApiTrackingInterceptor interceptor = new ApiTrackingInterceptor(null);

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
  }
}
