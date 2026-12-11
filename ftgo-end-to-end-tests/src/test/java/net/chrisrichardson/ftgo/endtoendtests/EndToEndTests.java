package net.chrisrichardson.ftgo.endtoendtests;

import net.chrisrichardson.ftgo.endtoendtests.common.AbstractEndToEndTests;

public class EndToEndTests extends AbstractEndToEndTests  {

  private String host = System.getenv("DOCKER_HOST_IP");
  private int applicationPort = 8081;

  @Override
  public String getHost() {
    return host;
  }

  @Override
  public int getApplicationPort() {
    return applicationPort;
  }

  @Override
  public String getOrderApiUsername() {
    String username = System.getenv("FTGO_E2E_ADMIN_USERNAME");
    return username == null || username.isEmpty() ? "e2e-admin" : username;
  }

  @Override
  public String getOrderApiPassword() {
    return System.getenv("FTGO_E2E_ADMIN_PASSWORD");
  }
}
