package net.chrisrichardson.ftgo;

import org.junit.Test;
import org.springframework.core.env.AbstractEnvironment;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class DatasourceTlsComplianceTest {

  @Test
  public void datasourceUrlEnforcesVerifiedTlsAndDisablesPublicKeyRetrievalByDefault() throws IOException {
    AbstractEnvironment env = new AbstractEnvironment() {
      @Override
      protected void customizePropertySources(MutablePropertySources propertySources) {
        // Intentionally omit systemEnvironment and systemProperties so host overrides do not affect default checks.
      }
    };
    env.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application.properties")));

    String url = env.getProperty("spring.datasource.url");
    assertNotNull("spring.datasource.url must be configured", url);
    assertTrue("Expected sslMode=VERIFY_IDENTITY by default, got: " + url, url.contains("sslMode=VERIFY_IDENTITY"));
    assertTrue("Expected allowPublicKeyRetrieval=false by default, got: " + url, url.contains("allowPublicKeyRetrieval=false"));
    assertFalse("Must not default to useSSL=false", url.contains("useSSL=false"));
    assertFalse("Must not default to allowPublicKeyRetrieval=true", url.contains("allowPublicKeyRetrieval=true"));
  }
}
