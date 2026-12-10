package net.chrisrichardson.ftgo.routing;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ftgo")
public class FtgoRoutingProperties {

  private Routing routing = new Routing();
  private Integration integration = new Integration();

  public Routing getRouting() {
    return routing;
  }

  public void setRouting(Routing routing) {
    this.routing = routing;
  }

  public Integration getIntegration() {
    return integration;
  }

  public void setIntegration(Integration integration) {
    this.integration = integration;
  }

  public static class Routing {
    private RoutingTarget consumer = RoutingTarget.MONOLITH;
    private RoutingTarget restaurant = RoutingTarget.MONOLITH;
    private RoutingTarget courier = RoutingTarget.MONOLITH;
    private RoutingTarget order = RoutingTarget.MONOLITH;

    public RoutingTarget getConsumer() {
      return consumer;
    }

    public void setConsumer(RoutingTarget consumer) {
      this.consumer = consumer;
    }

    public RoutingTarget getRestaurant() {
      return restaurant;
    }

    public void setRestaurant(RoutingTarget restaurant) {
      this.restaurant = restaurant;
    }

    public RoutingTarget getCourier() {
      return courier;
    }

    public void setCourier(RoutingTarget courier) {
      this.courier = courier;
    }

    public RoutingTarget getOrder() {
      return order;
    }

    public void setOrder(RoutingTarget order) {
      this.order = order;
    }
  }

  public static class Integration {
    private IntegrationMode consumer = IntegrationMode.IN_PROCESS;
    private IntegrationMode restaurant = IntegrationMode.IN_PROCESS;
    private IntegrationMode courier = IntegrationMode.IN_PROCESS;

    public IntegrationMode getConsumer() {
      return consumer;
    }

    public void setConsumer(IntegrationMode consumer) {
      this.consumer = consumer;
    }

    public IntegrationMode getRestaurant() {
      return restaurant;
    }

    public void setRestaurant(IntegrationMode restaurant) {
      this.restaurant = restaurant;
    }

    public IntegrationMode getCourier() {
      return courier;
    }

    public void setCourier(IntegrationMode courier) {
      this.courier = courier;
    }
  }
}
