package net.chrisrichardson.ftgo.routing;

import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerConfiguration;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerRepository;
import net.chrisrichardson.ftgo.consumerservice.domain.LocalConsumerValidation;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.courierservice.domain.CourierServiceConfiguration;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierAssignment;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierDeliveryReader;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.domain.LocalRestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.domain.RestaurantRepository;
import net.chrisrichardson.ftgo.restaurantservice.domain.RestaurantServiceDomainConfiguration;
import org.junit.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

public class FtgoRoutingSelectorContextTest {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
          .withUserConfiguration(FtgoRoutingConfiguration.class, StubPortAdaptersConfiguration.class);

  @Test
  public void missingConfigDefaultsToMonolithAndInProcessLocalAdapters() {
    contextRunner.run(context -> {
      assertThat(context).hasNotFailed();
      FtgoRoutingProperties properties = context.getBean(FtgoRoutingProperties.class);
      assertThat(properties.getRouting().getConsumer()).isEqualTo(RoutingTarget.MONOLITH);
      assertThat(properties.getRouting().getRestaurant()).isEqualTo(RoutingTarget.MONOLITH);
      assertThat(properties.getRouting().getCourier()).isEqualTo(RoutingTarget.MONOLITH);
      assertThat(properties.getRouting().getOrder()).isEqualTo(RoutingTarget.MONOLITH);
      assertThat(properties.getIntegration().getConsumer()).isEqualTo(IntegrationMode.IN_PROCESS);
      assertThat(properties.getIntegration().getRestaurant()).isEqualTo(IntegrationMode.IN_PROCESS);
      assertThat(properties.getIntegration().getCourier()).isEqualTo(IntegrationMode.IN_PROCESS);

      assertThat(AopUtils.getTargetClass(context.getBean(ConsumerValidation.class)))
              .isEqualTo(LocalConsumerValidation.class);
      assertThat(AopUtils.getTargetClass(context.getBean(RestaurantCatalog.class)))
              .isEqualTo(LocalRestaurantCatalog.class);
      assertThat(AopUtils.getTargetClass(context.getBean(CourierAssignment.class)))
              .isEqualTo(LocalCourierAssignment.class);
      assertThat(AopUtils.getTargetClass(context.getBean(CourierDeliveryReader.class)))
              .isEqualTo(LocalCourierDeliveryReader.class);
    });
  }

  @Test
  public void explicitDefaultOffConfigActivatesOnlyLocalAdapters() {
    contextRunner
            .withPropertyValues(
                    "ftgo.routing.consumer=monolith",
                    "ftgo.routing.restaurant=monolith",
                    "ftgo.routing.courier=monolith",
                    "ftgo.routing.order=monolith",
                    "ftgo.integration.consumer=in-process",
                    "ftgo.integration.restaurant=in-process",
                    "ftgo.integration.courier=in-process")
            .run(context -> {
              assertThat(context).hasNotFailed();
              assertThat(context).hasSingleBean(ConsumerValidation.class);
              assertThat(context).hasSingleBean(RestaurantCatalog.class);
              assertThat(context).hasSingleBean(CourierAssignment.class);
              assertThat(context).hasSingleBean(CourierDeliveryReader.class);
            });
  }

  @Test
  public void rejectsInconsistentServiceRoutingWithInProcessIntegration() {
    contextRunner
            .withPropertyValues("ftgo.routing.consumer=service")
            .run(context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                      .hasMessageContaining("Inconsistent routing for consumer");
            });
  }

  @Test
  public void rejectsInconsistentMonolithRoutingWithRemoteIntegration() {
    contextRunner
            .withPropertyValues("ftgo.integration.restaurant=remote")
            .run(context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                      .hasMessageContaining("Inconsistent routing for restaurant");
            });
  }

  @Test
  public void rejectsOrderServiceRoutingBeforeDownstreamContexts() {
    contextRunner
            .withPropertyValues("ftgo.routing.order=service")
            .run(context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                      .hasMessageContaining("Inconsistent routing for order");
            });
  }

  @Test
  public void rejectsRemoteConsumerWhenNoRemoteAdapterIsRegistered() {
    contextRunner
            .withPropertyValues(
                    "ftgo.routing.consumer=service",
                    "ftgo.integration.consumer=remote")
            .run(context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                      .hasMessageContaining("No remote adapter registered for consumer");
            });
  }

  @Test
  public void rejectsRemoteCourierWhenNoRemoteAdapterIsRegistered() {
    contextRunner
            .withPropertyValues(
                    "ftgo.routing.courier=service",
                    "ftgo.integration.courier=remote")
            .run(context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                      .hasMessageContaining("No remote adapter registered for courier");
            });
  }

  @Test
  public void rejectsUnknownRoutingTargetValue() {
    contextRunner
            .withPropertyValues("ftgo.routing.consumer=gateway")
            .run(context -> assertThat(context).hasFailed());
  }

  @Test
  public void rejectsUnknownIntegrationModeValue() {
    contextRunner
            .withPropertyValues("ftgo.integration.courier=grpc")
            .run(context -> assertThat(context).hasFailed());
  }

  @Test
  public void realServiceConfigurationsGateLocalAdaptersOnIntegrationProperty() throws Exception {
    assertLocalAdapterCondition(
            ConsumerConfiguration.class.getMethod("consumerValidation", ConsumerRepository.class),
            "consumer");
    assertLocalAdapterCondition(
            RestaurantServiceDomainConfiguration.class.getMethod("restaurantCatalog", RestaurantRepository.class),
            "restaurant");
    assertLocalAdapterCondition(
            CourierServiceConfiguration.class.getMethod("courierAssignment", CourierRepository.class),
            "courier");
    assertLocalAdapterCondition(
            CourierServiceConfiguration.class.getMethod("courierDeliveryReader", CourierRepository.class),
            "courier");
  }

  private void assertLocalAdapterCondition(java.lang.reflect.Method beanMethod, String contextName) {
    ConditionalOnProperty condition = beanMethod.getAnnotation(ConditionalOnProperty.class);
    assertThat(condition).as("Missing @ConditionalOnProperty on %s", beanMethod.getName()).isNotNull();
    assertThat(condition.prefix()).isEqualTo("ftgo.integration");
    assertThat(condition.name()).containsExactly(contextName);
    assertThat(condition.havingValue()).isEqualTo("in-process");
    assertThat(condition.matchIfMissing()).isTrue();
  }

  /**
   * Mirrors the {@link ConditionalOnProperty} wiring on {@link ConsumerConfiguration},
   * {@link RestaurantServiceDomainConfiguration}, and {@link CourierServiceConfiguration}
   * without requiring a JDBC DataSource.
   */
  @Configuration
  static class StubPortAdaptersConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "ftgo.integration", name = "consumer", havingValue = "in-process", matchIfMissing = true)
    public ConsumerValidation consumerValidation() {
      return new LocalConsumerValidation(mock(ConsumerRepository.class));
    }

    @Bean
    @ConditionalOnProperty(prefix = "ftgo.integration", name = "restaurant", havingValue = "in-process", matchIfMissing = true)
    public RestaurantCatalog restaurantCatalog() {
      return new LocalRestaurantCatalog(mock(RestaurantRepository.class));
    }

    @Bean
    @ConditionalOnProperty(prefix = "ftgo.integration", name = "courier", havingValue = "in-process", matchIfMissing = true)
    public CourierAssignment courierAssignment() {
      return new LocalCourierAssignment(mock(CourierRepository.class),
              new net.chrisrichardson.ftgo.courierservice.domain.DistanceOptimizedCourierAssignmentStrategy());
    }

    @Bean
    @ConditionalOnProperty(prefix = "ftgo.integration", name = "courier", havingValue = "in-process", matchIfMissing = true)
    public CourierDeliveryReader courierDeliveryReader() {
      return new LocalCourierDeliveryReader(mock(CourierRepository.class));
    }
  }
}
