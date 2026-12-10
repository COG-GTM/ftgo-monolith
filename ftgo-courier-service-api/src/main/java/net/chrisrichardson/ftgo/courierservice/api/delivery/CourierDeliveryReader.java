package net.chrisrichardson.ftgo.courierservice.api.delivery;

public interface CourierDeliveryReader {
  DeliveryActions readDelivery(long courierId, long orderId);
}
