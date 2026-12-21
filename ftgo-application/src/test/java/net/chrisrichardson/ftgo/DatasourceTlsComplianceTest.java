package net.chrisrichardson.ftgo;

import org.junit.Test;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class DatasourceTlsComplianceTest {

  @Test
  public void datasourceUrlEnforcesTlsAndDisablesPublicKeyRetrievalByDefault() throws IOException {
    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application.properties")));

    String url = env.getProperty("spring.datasource.url");
    assertNotNull("spring.datasource.url must be configured", url);
    assertTrue("Expected useSSL=true by default, got: " + url, url.contains("useSSL=true"));
    assertTrue("Expected requireSSL=true by default, got: " + url, url.contains("requireSSL=true"));
    assertTrue("Expected allowPublicKeyRetrieval=false by default, got: " + url, url.contains("allowPublicKeyRetrieval=false"));
    assertFalse("Must not default to useSSL=false", url.contains("useSSL=false"));
    assertFalse("Must not default to allowPublicKeyRetrieval=true", url.contains("allowPublicKeyRetrieval=true"));
  }
}
