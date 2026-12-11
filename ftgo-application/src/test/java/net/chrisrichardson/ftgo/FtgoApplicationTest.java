package net.chrisrichardson.ftgo;

import net.chrisrichardson.ftgo.consumerservice.main.ConsumerServiceConfiguration;
import net.chrisrichardson.ftgo.endtoendtests.common.AbstractEndToEndTests;
import net.chrisrichardson.ftgo.orderservice.main.OrderServiceConfiguration;
import net.chrisrichardson.ftgo.orderservice.web.security.OrderSecurityProperties;
import net.chrisrichardson.ftgo.restaurantservice.RestaurantServiceConfiguration;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit4.SpringRunner;

@RunWith(SpringRunner.class)
@SpringBootTest(classes=FtgoApplicationTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "ftgo.security.users[0].username=" + FtgoApplicationTest.ADMIN_USERNAME,
                "ftgo.security.users[0].password={noop}${random.uuid}",
                "ftgo.security.users[0].role=ADMIN"
        })
public class FtgoApplicationTest extends AbstractEndToEndTests {

  static final String ADMIN_USERNAME = "test-admin";

  @Configuration
  @EnableAutoConfiguration
  @ComponentScan
  @Import({ConsumerServiceConfiguration.class,
          OrderServiceConfiguration.class,
          RestaurantServiceConfiguration.class})
  public static class Config {

  }

  @LocalServerPort
  private int port;

  @Autowired
  private OrderSecurityProperties orderSecurityProperties;

  @Override
  public String getHost() {
    return "localhost";
  }

  @Override
  public int getApplicationPort() {
    return port;
  }

  @Override
  public String getOrderApiUsername() {
    return ADMIN_USERNAME;
  }

  @Override
  public String getOrderApiPassword() {
    return orderSecurityProperties.getUsers().get(0).getPassword().substring("{noop}".length());
  }
}
