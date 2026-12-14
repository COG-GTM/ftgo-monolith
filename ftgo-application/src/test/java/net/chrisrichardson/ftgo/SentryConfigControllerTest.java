package net.chrisrichardson.ftgo;

import org.junit.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SentryConfigControllerTest {

  @Test
  public void sentryConfigDefaultsDisablePiiAndDsn() {
    SentryConfigController controller = new SentryConfigController();
    ReflectionTestUtils.setField(controller, "dsn", "");
    ReflectionTestUtils.setField(controller, "environment", "demo");
    ReflectionTestUtils.setField(controller, "sendDefaultPii", false);

    Map<String, Object> config = controller.sentryConfig();
    assertEquals("", config.get("dsn"));
    assertEquals("demo", config.get("environment"));
    assertEquals(Boolean.FALSE, config.get("sendDefaultPii"));
  }

  @Test
  public void applicationPropertiesDefaultsSendDefaultPiiToFalse() throws Exception {
    Properties props = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application.properties"));
    String sendDefaultPii = props.getProperty("sentry.send-default-pii");
    assertEquals("${SENTRY_SEND_DEFAULT_PII:false}", sendDefaultPii);
  }

  @Test
  public void sentryInitEnforcesMaskingAndDisablesUnboundedReplays() throws Exception {
    String script = StreamUtils.copyToString(
            new ClassPathResource("static/js/sentry-init.js").getInputStream(),
            StandardCharsets.UTF_8);

    assertTrue(script.contains("maskAllText: true"));
    assertTrue(script.contains("maskAllInputs: true"));
    assertTrue(script.contains("blockAllMedia: true"));
    assertTrue(script.contains("enableScreenshot: false"));
    assertTrue(script.contains("tracesSampleRate: 0.0"));
    assertTrue(script.contains("replaysSessionSampleRate: 0.0"));
    assertTrue(script.contains("replaysOnErrorSampleRate: 0.0"));
    assertFalse(script.contains("maskAllText: false"));
    assertFalse(script.contains("blockAllMedia: false"));
    assertFalse(script.contains("enableScreenshot: true"));
  }
}
