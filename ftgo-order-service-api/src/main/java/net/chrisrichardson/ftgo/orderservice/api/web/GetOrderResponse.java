package net.chrisrichardson.ftgo.orderservice.api.web;

import net.chrisrichardson.ftgo.common.api.web.DeliveryActionResponse;

import java.time.LocalDateTime;
import java.util.List;

public class GetOrderResponse {
  private long orderId;
  private String state;
  private String orderTotal;
  private String restaurantName;
  private Long assignedCourier;
  private List<DeliveryActionResponse> courierActions;
  private LocalDateTime estimatedDeliveryTime;

  private GetOrderResponse() {
  }

  public Long getAssignedCourier() {
    return assignedCourier;
  }

  public void setAssignedCourier(Long assignedCourier) {
    this.assignedCourier = assignedCourier;
  }

  public GetOrderResponse(long orderId, String state, String orderTotal, String restaurantName,
                           Long assignedCourier, List<DeliveryActionResponse> courierActions,
                           LocalDateTime estimatedDeliveryTime) {
    this.orderId = orderId;
    this.state = state;
    this.orderTotal = orderTotal;
    this.restaurantName = restaurantName;
    this.assignedCourier = assignedCourier;
    this.courierActions = courierActions;
    this.estimatedDeliveryTime = estimatedDeliveryTime;
  }

  public String getOrderTotal() {
    return orderTotal;
  }

  public void setOrderTotal(String orderTotal) {
    this.orderTotal = orderTotal;
  }

  public long getOrderId() {
    return orderId;
  }

  public void setOrderId(long orderId) {
    this.orderId = orderId;
  }

  public String getState() {
    return state;
  }

  public void setState(String state) {
    this.state = state;
  }

  public String getRestaurantName() {
    return restaurantName;
  }

  public List<DeliveryActionResponse> getCourierActions() {
    return courierActions;
  }

  public void setCourierActions(List<DeliveryActionResponse> courierActions) {
    this.courierActions = courierActions;
  }

  public LocalDateTime getEstimatedDeliveryTime() {
    return estimatedDeliveryTime;
  }

  public void setEstimatedDeliveryTime(LocalDateTime estimatedDeliveryTime) {
    this.estimatedDeliveryTime = estimatedDeliveryTime;
  }
}
