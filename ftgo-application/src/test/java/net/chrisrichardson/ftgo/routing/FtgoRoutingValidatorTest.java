package net.chrisrichardson.ftgo.routing;

import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerRepository;
import net.chrisrichardson.ftgo.consumerservice.domain.LocalConsumerValidation;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.courierservice.domain.DistanceOptimizedCourierAssignmentStrategy;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierAssignment;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierDeliveryReader;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.domain.LocalRestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.domain.RestaurantRepository;
import org.junit.Test;
import org.springframework.aop.framework.ProxyFactory;

import static org.hamcrest.CoreMatchers.containsString;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;

public class FtgoRoutingValidatorTest {

  private final FtgoRoutingValidator validator = new FtgoRoutingValidator();

  @Test
  public void acceptsDefaultAllMonolithAndInProcess() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    validator.validateAdapters(
            properties,
            localConsumerValidation(),
            localRestaurantCatalog(),
            localCourierAssignment(),
            localCourierDeliveryReader());
  }

  @Test
  public void acceptsProxiedLocalAdapters() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    ProxyFactory proxyFactory = new ProxyFactory(localConsumerValidation());
    proxyFactory.setInterfaces(ConsumerValidation.class);
    ConsumerValidation proxied = (ConsumerValidation) proxyFactory.getProxy();

    validator.validateAdapters(
            properties,
            proxied,
            localRestaurantCatalog(),
            localCourierAssignment(),
            localCourierDeliveryReader());
  }

  @Test
  public void rejectsConsumerServiceWithInProcessIntegration() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getRouting().setConsumer(RoutingTarget.SERVICE);
    assertConsistencyFailure(properties, "Inconsistent routing for consumer");
  }

  @Test
  public void rejectsConsumerMonolithWithRemoteIntegration() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getIntegration().setConsumer(IntegrationMode.REMOTE);
    assertConsistencyFailure(properties, "Inconsistent routing for consumer");
  }

  @Test
  public void rejectsRestaurantServiceWithInProcessIntegration() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getRouting().setRestaurant(RoutingTarget.SERVICE);
    assertConsistencyFailure(properties, "Inconsistent routing for restaurant");
  }

  @Test
  public void rejectsRestaurantMonolithWithRemoteIntegration() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getIntegration().setRestaurant(IntegrationMode.REMOTE);
    assertConsistencyFailure(properties, "Inconsistent routing for restaurant");
  }

  @Test
  public void rejectsCourierServiceWithInProcessIntegration() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getRouting().setCourier(RoutingTarget.SERVICE);
    assertConsistencyFailure(properties, "Inconsistent routing for courier");
  }

  @Test
  public void rejectsCourierMonolithWithRemoteIntegration() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getIntegration().setCourier(IntegrationMode.REMOTE);
    assertConsistencyFailure(properties, "Inconsistent routing for courier");
  }

  @Test
  public void rejectsOrderServiceWhenDownstreamStillMonolith() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getRouting().setOrder(RoutingTarget.SERVICE);
    assertConsistencyFailure(properties, "Inconsistent routing for order");
  }

  @Test
  public void rejectsRemoteModeWithoutRemoteAdapter() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getRouting().setConsumer(RoutingTarget.SERVICE);
    properties.getIntegration().setConsumer(IntegrationMode.REMOTE);

    try {
      validator.validateAdapters(
              properties,
              null,
              localRestaurantCatalog(),
              localCourierAssignment(),
              localCourierDeliveryReader());
      fail("Expected missing remote adapter to be rejected");
    } catch (IllegalStateException ex) {
      assertThat(ex.getMessage(), containsString("No remote adapter registered for consumer"));
    }
  }

  @Test
  public void rejectsRemoteModeWithLocalAdapter() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    properties.getRouting().setConsumer(RoutingTarget.SERVICE);
    properties.getIntegration().setConsumer(IntegrationMode.REMOTE);

    try {
      validator.validateAdapters(
              properties,
              localConsumerValidation(),
              localRestaurantCatalog(),
              localCourierAssignment(),
              localCourierDeliveryReader());
      fail("Expected local adapter under remote mode to be rejected");
    } catch (IllegalStateException ex) {
      assertThat(ex.getMessage(), containsString("must not use local LocalConsumerValidation"));
    }
  }

  @Test
  public void rejectsInProcessModeWithNonLocalAdapter() {
    FtgoRoutingProperties properties = new FtgoRoutingProperties();
    ConsumerValidation nonLocal = mock(ConsumerValidation.class);

    try {
      validator.validateAdapters(
              properties,
              nonLocal,
              localRestaurantCatalog(),
              localCourierAssignment(),
              localCourierDeliveryReader());
      fail("Expected non-local adapter under in-process mode to be rejected");
    } catch (IllegalStateException ex) {
      assertThat(ex.getMessage(), containsString("Unexpected adapter for consumer"));
    }
  }

  private void assertConsistencyFailure(FtgoRoutingProperties properties, String expectedMessage) {
    try {
      validator.validateConsistency(properties);
      fail("Expected IllegalStateException containing: " + expectedMessage);
    } catch (IllegalStateException ex) {
      assertThat(ex.getMessage(), containsString(expectedMessage));
    }
  }

  private ConsumerValidation localConsumerValidation() {
    return new LocalConsumerValidation(mock(ConsumerRepository.class));
  }

  private RestaurantCatalog localRestaurantCatalog() {
    return new LocalRestaurantCatalog(mock(RestaurantRepository.class));
  }

  private CourierAssignment localCourierAssignment() {
    return new LocalCourierAssignment(mock(CourierRepository.class), new DistanceOptimizedCourierAssignmentStrategy());
  }

  private CourierDeliveryReader localCourierDeliveryReader() {
    return new LocalCourierDeliveryReader(mock(CourierRepository.class));
  }
}
