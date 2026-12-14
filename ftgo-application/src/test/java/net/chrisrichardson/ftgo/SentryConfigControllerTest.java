package net.chrisrichardson.ftgo;

import org.junit.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SentryConfigControllerTest {

  @Test
  public void springPropertyBindingDefaultsSendDefaultPiiToFalse() throws Exception {
    try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext()) {
      ctx.getEnvironment().getPropertySources().addFirst(
              new ResourcePropertySource(new ClassPathResource("application.properties")));
      ctx.register(PropertySourcesPlaceholderConfigurer.class, SentryConfigController.class);
      ctx.refresh();

      SentryConfigController controller = ctx.getBean(SentryConfigController.class);
      Map<String, Object> config = controller.sentryConfig();
      assertEquals("", config.get("dsn"));
      assertEquals("demo", config.get("environment"));
      assertEquals(Boolean.FALSE, config.get("sendDefaultPii"));
    }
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
    assertTrue(script.contains("showName: false"));
    assertTrue(script.contains("showEmail: false"));
    assertTrue(Pattern.compile("tracesSampleRate:\\s*0(?:\\.0)?\\s*[,}]").matcher(script).find());
    assertTrue(Pattern.compile("replaysSessionSampleRate:\\s*0(?:\\.0)?\\s*[,}]").matcher(script).find());
    assertTrue(Pattern.compile("replaysOnErrorSampleRate:\\s*0(?:\\.0)?\\s*[,}]").matcher(script).find());
    assertFalse(script.contains("maskAllText: false"));
    assertFalse(script.contains("blockAllMedia: false"));
    assertFalse(script.contains("enableScreenshot: true"));
  }
}
