package net.chrisrichardson.ftgo.routing;

import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.consumerservice.domain.LocalConsumerValidation;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierAssignment;
import net.chrisrichardson.ftgo.courierservice.domain.LocalCourierDeliveryReader;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.domain.LocalRestaurantCatalog;
import org.springframework.aop.support.AopUtils;

public class FtgoRoutingValidator {

  public void validateConsistency(FtgoRoutingProperties properties) {
    if (properties == null || properties.getRouting() == null || properties.getIntegration() == null) {
      throw new IllegalStateException("ftgo.routing and ftgo.integration properties must not be null");
    }

    FtgoRoutingProperties.Routing routing = properties.getRouting();
    FtgoRoutingProperties.Integration integration = properties.getIntegration();

    validateContextPair("consumer", routing.getConsumer(), integration.getConsumer());
    validateContextPair("restaurant", routing.getRestaurant(), integration.getRestaurant());
    validateContextPair("courier", routing.getCourier(), integration.getCourier());

    if (routing.getOrder() == null) {
      throw new IllegalStateException("ftgo.routing.order must not be null");
    }

    if (routing.getOrder() == RoutingTarget.SERVICE) {
      if (routing.getConsumer() != RoutingTarget.SERVICE
              || routing.getRestaurant() != RoutingTarget.SERVICE
              || routing.getCourier() != RoutingTarget.SERVICE) {
        throw new IllegalStateException(
                "Inconsistent routing for order: ftgo.routing.order=service requires consumer, restaurant, "
                        + "and courier to be routed to service first");
      }
    }
  }

  public void validateAdapters(FtgoRoutingProperties properties,
                               ConsumerValidation consumerValidation,
                               RestaurantCatalog restaurantCatalog,
                               CourierAssignment courierAssignment,
                               CourierDeliveryReader courierDeliveryReader) {
    validateConsistency(properties);

    FtgoRoutingProperties.Integration integration = properties.getIntegration();
    validatePortAdapter("consumer", "ConsumerValidation", integration.getConsumer(),
            consumerValidation, LocalConsumerValidation.class);
    validatePortAdapter("restaurant", "RestaurantCatalog", integration.getRestaurant(),
            restaurantCatalog, LocalRestaurantCatalog.class);
    validatePortAdapter("courier", "CourierAssignment", integration.getCourier(),
            courierAssignment, LocalCourierAssignment.class);
    validatePortAdapter("courier", "CourierDeliveryReader", integration.getCourier(),
            courierDeliveryReader, LocalCourierDeliveryReader.class);
  }

  private void validateContextPair(String context, RoutingTarget target, IntegrationMode mode) {
    if (target == null) {
      throw new IllegalStateException("ftgo.routing." + context + " must not be null");
    }
    if (mode == null) {
      throw new IllegalStateException("ftgo.integration." + context + " must not be null");
    }
    if (target == RoutingTarget.SERVICE && mode == IntegrationMode.IN_PROCESS) {
      throw new IllegalStateException(
              "Inconsistent routing for " + context + ": ftgo.routing." + context + "=service cannot be combined with "
                      + "ftgo.integration." + context + "=in-process (split-brain writer/reader state)");
    }
    if (target == RoutingTarget.MONOLITH && mode == IntegrationMode.REMOTE) {
      throw new IllegalStateException(
              "Inconsistent routing for " + context + ": ftgo.routing." + context + "=monolith cannot be combined with "
                      + "ftgo.integration." + context + "=remote (split-brain writer/reader state)");
    }
  }

  private void validatePortAdapter(String context, String portName, IntegrationMode mode,
                                   Object adapter, Class<?> localAdapterClass) {
    Class<?> targetClass = adapter == null ? null : AopUtils.getTargetClass(adapter);
    if (mode == IntegrationMode.IN_PROCESS) {
      if (adapter == null) {
        throw new IllegalStateException(
                "Missing local adapter for " + context + ": ftgo.integration." + context + "=in-process requires "
                        + localAdapterClass.getSimpleName() + " for " + portName);
      }
      if (!localAdapterClass.isAssignableFrom(targetClass)) {
        throw new IllegalStateException(
                "Unexpected adapter for " + context + ": ftgo.integration." + context + "=in-process expected "
                        + localAdapterClass.getSimpleName() + " for " + portName + " but found "
                        + targetClass.getName());
      }
    } else if (mode == IntegrationMode.REMOTE) {
      if (adapter == null) {
        throw new IllegalStateException(
                "No remote adapter registered for " + context + ": ftgo.integration." + context + "=remote requires "
                        + "a remote " + portName + " adapter (monolith currently provides only in-process adapters)");
      }
      if (localAdapterClass.isAssignableFrom(targetClass)) {
        throw new IllegalStateException(
                "Invalid adapter for " + context + ": ftgo.integration." + context + "=remote must not use local "
                        + localAdapterClass.getSimpleName() + " for " + portName);
      }
    }
  }
}
