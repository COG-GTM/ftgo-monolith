package net.chrisrichardson.ftgo.courierservice.api.delivery;

import java.time.LocalDateTime;
import java.util.List;

public final class DeliveryActions {
  private final List<DeliveryAction> actions;
  private final LocalDateTime estimatedDeliveryTime;

  public DeliveryActions(List<DeliveryAction> actions, LocalDateTime estimatedDeliveryTime) {
    this.actions = actions;
    this.estimatedDeliveryTime = estimatedDeliveryTime;
  }

  public List<DeliveryAction> getActions() {
    return actions;
  }

  public LocalDateTime getEstimatedDeliveryTime() {
    return estimatedDeliveryTime;
  }

  public static final class DeliveryAction {
    public enum Type {
      PICKUP, DROPOFF
    }

    private final Type type;
    private final LocalDateTime time;

    public DeliveryAction(Type type, LocalDateTime time) {
      this.type = type;
      this.time = time;
    }

    public Type getType() {
      return type;
    }

    public LocalDateTime getTime() {
      return time;
    }
  }
}
