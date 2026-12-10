package net.chrisrichardson.ftgo.routing;

import net.chrisrichardson.ftgo.FtgoApplicationTest;
import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.consumerservice.domain.LocalConsumerValidation;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierAssignment;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierDeliveryReader;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.domain.LocalRestaurantCatalog;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit4.SpringRunner;

import static org.assertj.core.api.Assertions.assertThat;

@RunWith(SpringRunner.class)
@SpringBootTest(classes = FtgoApplicationTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class FtgoMonolithRoutingIntegrationTest {

  @LocalServerPort
  private int port;

  @Autowired
  private ApplicationContext applicationContext;

  @Autowired
  private TestRestTemplate restTemplate;

  @Autowired
  private FtgoRoutingProperties routingProperties;

  @Autowired
  private ConsumerValidation consumerValidation;

  @Autowired
  private RestaurantCatalog restaurantCatalog;

  @Autowired
  private CourierAssignment courierAssignment;

  @Autowired
  private CourierDeliveryReader courierDeliveryReader;

  @Test
  public void monolithBootsWithLocalAdaptersAndRetainsDashboardAndSwaggerRoutes() {
    assertThat(routingProperties.getRouting().getConsumer()).isEqualTo(RoutingTarget.MONOLITH);
    assertThat(routingProperties.getRouting().getRestaurant()).isEqualTo(RoutingTarget.MONOLITH);
    assertThat(routingProperties.getRouting().getCourier()).isEqualTo(RoutingTarget.MONOLITH);
    assertThat(routingProperties.getRouting().getOrder()).isEqualTo(RoutingTarget.MONOLITH);
    assertThat(routingProperties.getIntegration().getConsumer()).isEqualTo(IntegrationMode.IN_PROCESS);
    assertThat(routingProperties.getIntegration().getRestaurant()).isEqualTo(IntegrationMode.IN_PROCESS);
    assertThat(routingProperties.getIntegration().getCourier()).isEqualTo(IntegrationMode.IN_PROCESS);

    assertThat(applicationContext.getBeansOfType(FtgoRoutingSelectorContextTest.StubPortAdaptersConfiguration.class))
            .isEmpty();

    assertThat(AopUtils.getTargetClass(consumerValidation)).isEqualTo(LocalConsumerValidation.class);
    assertThat(AopUtils.getTargetClass(restaurantCatalog)).isEqualTo(LocalRestaurantCatalog.class);
    assertThat(AopUtils.getTargetClass(courierAssignment)).isEqualTo(LocalCourierAssignment.class);
    assertThat(AopUtils.getTargetClass(courierDeliveryReader)).isEqualTo(LocalCourierDeliveryReader.class);

    ResponseEntity<String> dashboard = restTemplate.getForEntity(url("/"), String.class);
    assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(dashboard.getBody()).contains("FTGO");

    ResponseEntity<String> sentryConfig = restTemplate.getForEntity(url("/config/sentry"), String.class);
    assertThat(sentryConfig.getStatusCode()).isEqualTo(HttpStatus.OK);

    ResponseEntity<String> swaggerDocs = restTemplate.getForEntity(url("/v2/api-docs"), String.class);
    assertThat(swaggerDocs.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(swaggerDocs.getBody()).contains("/orders");
  }

  private String url(String path) {
    return "http://localhost:" + port + path;
  }
}
