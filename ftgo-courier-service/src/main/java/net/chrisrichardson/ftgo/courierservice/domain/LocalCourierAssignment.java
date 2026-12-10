package net.chrisrichardson.ftgo.courierservice.domain;

import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.domain.Action;
import net.chrisrichardson.ftgo.domain.Courier;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

public class LocalCourierAssignment implements CourierAssignment {
  private final Logger logger = LoggerFactory.getLogger(getClass());
  private final CourierRepository courierRepository;
  private final CourierAssignmentStrategy strategy;

  public LocalCourierAssignment(CourierRepository courierRepository, CourierAssignmentStrategy strategy) {
    this.courierRepository = courierRepository;
    this.strategy = strategy;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public long scheduleDelivery(long orderId, Double pickupLatitude, Double pickupLongitude, LocalDateTime readyBy) {
    Courier courier = strategy.assignCourier(courierRepository.findAllAvailable(), pickupLatitude, pickupLongitude);
    courier.addAction(Action.makePickup(orderId));

    LocalDateTime estimatedDeliveryTime = estimateDeliveryTime(courier, pickupLatitude, pickupLongitude, readyBy);
    courier.addAction(Action.makeDropoff(orderId, estimatedDeliveryTime));

    logger.info("Order {} assigned to courier {} (active deliveries: {}, ETA: {})",
            orderId, courier.getId(), courier.getActiveDeliveryCount(), estimatedDeliveryTime);
    return courier.getId();
  }

  private LocalDateTime estimateDeliveryTime(Courier courier, Double pickupLatitude, Double pickupLongitude,
                                             LocalDateTime readyBy) {
    if (courier.hasLocation() && pickupLatitude != null) {
      double pickupDistance = DistanceOptimizedCourierAssignmentStrategy.haversineDistance(
              courier.getCurrentLatitude(), courier.getCurrentLongitude(), pickupLatitude, pickupLongitude);
      long pickupMinutes = (long) DistanceOptimizedCourierAssignmentStrategy.estimateDeliveryMinutes(pickupDistance);
      LocalDateTime pickupArrival = LocalDateTime.now().plusMinutes(pickupMinutes);
      LocalDateTime effectiveReadyTime = pickupArrival.isAfter(readyBy) ? pickupArrival : readyBy;
      return effectiveReadyTime.plusMinutes(15);
    }
    return readyBy.plusMinutes(30);
  }
}
