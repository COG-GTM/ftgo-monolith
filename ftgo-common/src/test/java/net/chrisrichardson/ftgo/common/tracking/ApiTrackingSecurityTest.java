package net.chrisrichardson.ftgo.common.tracking;

import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ApiTrackingSecurityTest {

  @Test
  public void failsClosedWhenTokenIsNotConfigured() throws Exception {
    ApiTrackingAuthInterceptor interceptor = new ApiTrackingAuthInterceptor("");
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tracking/logs");
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer any-token");
    MockHttpServletResponse response = new MockHttpServletResponse();

    boolean allowed = interceptor.preHandle(request, response, new Object());

    assertFalse(allowed);
    assertEquals(401, response.getStatus());
  }

  @Test
  public void rejectsMissingAuthorizationHeader() throws Exception {
    ApiTrackingAuthInterceptor interceptor = new ApiTrackingAuthInterceptor("secret-operator-token");
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tracking/logs");
    MockHttpServletResponse response = new MockHttpServletResponse();

    boolean allowed = interceptor.preHandle(request, response, new Object());

    assertFalse(allowed);
    assertEquals(401, response.getStatus());
  }

  @Test
  public void rejectsInvalidBearerToken() throws Exception {
    ApiTrackingAuthInterceptor interceptor = new ApiTrackingAuthInterceptor("secret-operator-token");
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tracking/logs");
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer wrong-token");
    MockHttpServletResponse response = new MockHttpServletResponse();

    boolean allowed = interceptor.preHandle(request, response, new Object());

    assertFalse(allowed);
    assertEquals(401, response.getStatus());
  }

  @Test
  public void allowsValidBearerToken() throws Exception {
    ApiTrackingAuthInterceptor interceptor = new ApiTrackingAuthInterceptor("secret-operator-token");
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tracking/logs");
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer secret-operator-token");
    MockHttpServletResponse response = new MockHttpServletResponse();

    boolean allowed = interceptor.preHandle(request, response, new Object());

    assertTrue(allowed);
    assertEquals(200, response.getStatus());
  }

  @Test
  public void redactsQueryStringValuesAndRawExceptionMessages() {
    AtomicReference<ApiRequestLog> savedRef = new AtomicReference<>();
    ApiRequestLogRepository repository = (ApiRequestLogRepository) Proxy.newProxyInstance(
            ApiRequestLogRepository.class.getClassLoader(),
            new Class<?>[]{ApiRequestLogRepository.class},
            (proxy, method, args) -> {
              if ("save".equals(method.getName()) && args != null && args.length == 1) {
                savedRef.set((ApiRequestLog) args[0]);
                return args[0];
              }
              return null;
            });
    ApiTrackingInterceptor interceptor = new ApiTrackingInterceptor(repository);

    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/orders");
    request.setQueryString("consumerId=42&token=secret123");
    MockHttpServletResponse response = new MockHttpServletResponse();
    response.setStatus(500);

    interceptor.preHandle(request, response, new Object());
    interceptor.afterCompletion(request, response, new Object(),
            new IllegalStateException("SQL error exposing internal table details"));

    ApiRequestLog saved = savedRef.get();
    assertNotNull(saved);
    assertEquals("consumerId=[REDACTED]&token=[REDACTED]", saved.getQueryString());
    assertEquals("IllegalStateException", saved.getErrorMessage());
  }

  @Test
  public void handlesNullAndEmptyQueryString() {
    assertNull(ApiTrackingInterceptor.redactQueryString(null));
    assertEquals("", ApiTrackingInterceptor.redactQueryString(""));
  }

  @Test
  public void allowsCaseInsensitiveBearerScheme() throws Exception {
    ApiTrackingAuthInterceptor interceptor = new ApiTrackingAuthInterceptor("secret-operator-token");
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tracking/logs");
    request.addHeader(HttpHeaders.AUTHORIZATION, "bearer secret-operator-token");
    MockHttpServletResponse response = new MockHttpServletResponse();

    boolean allowed = interceptor.preHandle(request, response, new Object());

    assertTrue(allowed);
    assertEquals(200, response.getStatus());
  }

  @Test
  public void capsRedactedQueryStringAtColumnLimit() {
    StringBuilder query = new StringBuilder();
    for (int i = 0; i < 400; i++) {
      if (i > 0) {
        query.append('&');
      }
      query.append('k').append(i).append("=1");
    }
    String redacted = ApiTrackingInterceptor.redactQueryString(query.toString());
    assertEquals(ApiTrackingInterceptor.MAX_QUERY_STRING_LENGTH, redacted.length());
  }
}
