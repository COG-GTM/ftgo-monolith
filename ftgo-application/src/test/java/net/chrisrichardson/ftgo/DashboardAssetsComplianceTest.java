package net.chrisrichardson.ftgo;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

public class DashboardAssetsComplianceTest {

  private String readResource(String path) throws IOException {
    try (InputStream is = getClass().getClassLoader().getResourceAsStream(path)) {
      assertNotNull("Expected static asset on classpath: " + path, is);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      int n;
      while ((n = is.read(buf)) != -1) {
        out.write(buf, 0, n);
      }
      return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
  }

  @Test
  public void indexHtmlDoesNotReferenceGoogleFonts() throws IOException {
    String html = readResource("static/index.html");
    assertFalse("index.html must not egress to fonts.googleapis.com", html.contains("fonts.googleapis.com"));
    assertFalse("index.html must not egress to fonts.gstatic.com", html.contains("fonts.gstatic.com"));
  }

  @Test
  public void styleCssDoesNotReferenceGoogleFonts() throws IOException {
    String css = readResource("static/css/style.css");
    assertFalse("style.css must not egress to fonts.googleapis.com", css.contains("fonts.googleapis.com"));
    assertFalse("style.css must not egress to fonts.gstatic.com", css.contains("fonts.gstatic.com"));
  }
}
