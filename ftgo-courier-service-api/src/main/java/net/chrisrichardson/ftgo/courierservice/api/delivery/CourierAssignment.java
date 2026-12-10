package net.chrisrichardson.ftgo.courierservice.api.delivery;

import java.time.LocalDateTime;

public interface CourierAssignment {
  long scheduleDelivery(long orderId, Double pickupLatitude, Double pickupLongitude, LocalDateTime readyBy);
}
