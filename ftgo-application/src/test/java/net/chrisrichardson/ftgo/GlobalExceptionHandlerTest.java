package net.chrisrichardson.ftgo;

import com.fasterxml.jackson.core.exc.StreamConstraintsException;
import net.chrisrichardson.ftgo.common.ErrorResponse;
import org.junit.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class GlobalExceptionHandlerTest {

  @Test
  public void handleHttpMessageNotReadableReturnsStructuredBadRequest() {
    GlobalExceptionHandler handler = new GlobalExceptionHandler();
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/consumers");
    HttpMessageNotReadableException ex = new HttpMessageNotReadableException(
            "JSON parse error",
            new StreamConstraintsException("Document nesting depth exceeds maximum"));

    ResponseEntity<ErrorResponse> response = handler.handleHttpMessageNotReadable(ex, request);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(400, response.getBody().getStatus());
    assertEquals("Bad Request", response.getBody().getError());
    assertEquals("Malformed or unreadable request body", response.getBody().getMessage());
    assertEquals("/consumers", response.getBody().getPath());
  }
}
