package net.chrisrichardson.ftgo.courierservice.domain;

import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.courierservice.api.delivery.DeliveryActions;
import net.chrisrichardson.ftgo.courierservice.api.delivery.DeliveryActions.DeliveryAction;
import net.chrisrichardson.ftgo.domain.Action;
import net.chrisrichardson.ftgo.domain.ActionType;
import net.chrisrichardson.ftgo.domain.Courier;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static java.util.stream.Collectors.toList;

public class LocalCourierDeliveryReader implements CourierDeliveryReader {
  private final CourierRepository courierRepository;

  public LocalCourierDeliveryReader(CourierRepository courierRepository) {
    this.courierRepository = courierRepository;
  }

  @Override
  @Transactional(readOnly = true)
  public DeliveryActions readDelivery(long courierId, long orderId) {
    Courier courier = courierRepository.findById(courierId)
            .orElseThrow(() -> new CourierNotFoundException(courierId));
    List<Action> actions = courier.actionsForDelivery(orderId);
    LocalDateTime estimatedDeliveryTime = actions.stream()
            .filter(action -> action.getType() == ActionType.DROPOFF)
            .map(Action::getTime)
            .findFirst()
            .orElse(null);
    return new DeliveryActions(actions.stream()
            .map(action -> new DeliveryAction(
                    action.getType() == null ? null : DeliveryAction.Type.valueOf(action.getType().name()),
                    action.getTime()))
            .collect(toList()), estimatedDeliveryTime);
  }
}
