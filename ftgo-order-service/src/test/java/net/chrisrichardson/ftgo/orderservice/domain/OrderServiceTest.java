package net.chrisrichardson.ftgo.orderservice.domain;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.domain.*;
import net.chrisrichardson.ftgo.orderservice.web.MenuItemIdAndQuantity;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantSnapshot;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class OrderServiceTest {

  private static final long RESTAURANT_ID = 37L;

  private final OrderRepository orders = mock(OrderRepository.class);
  private final RestaurantCatalog catalog = mock(RestaurantCatalog.class);
  private final ConsumerValidation consumers = mock(ConsumerValidation.class);
  private final CourierAssignment courierAssignment = mock(CourierAssignment.class);
  private final OrderService service = new OrderService(orders, catalog, Optional.empty(), consumers,
          courierAssignment);

  @Test
  public void snapshotsLineItemsAndStoresRestaurantId() {
    RestaurantSnapshot.MenuItem item = new RestaurantSnapshot.MenuItem("soup", "Soup", new Money("5.25"));
    when(catalog.findById(RESTAURANT_ID)).thenReturn(Optional.of(
            new RestaurantSnapshot(RESTAURANT_ID, "Test Kitchen", Collections.singletonList(item), null)));

    Order order = service.createOrder(7L, RESTAURANT_ID,
            Collections.singletonList(new MenuItemIdAndQuantity("soup", 2)));

    assertEquals(Long.valueOf(RESTAURANT_ID), order.getRestaurantId());
    assertEquals(Collections.singletonList(new OrderLineItem("soup", "Soup", new Money("5.25"), 2)),
            order.getLineItems());
    verify(consumers).validateOrderForConsumer(7L, new Money("10.50"));
    verify(orders).save(order);
  }

  @Test
  public void usesCatalogPickupCoordinatesForAssignmentAndEta() {
    Address pickup = new Address("1 Main", null, "Oakland", "CA", "94612", 37.8044, -122.2712);
    when(catalog.findById(RESTAURANT_ID)).thenReturn(Optional.of(
            new RestaurantSnapshot(RESTAURANT_ID, "Test Kitchen", Collections.emptyList(), pickup)));

    Order order = new Order(7L, RESTAURANT_ID, Collections.emptyList());
    order.setId(123L);
    when(orders.findById(123L)).thenReturn(Optional.of(order));
    LocalDateTime readyBy = LocalDateTime.now().plusHours(1);
    when(courierAssignment.scheduleDelivery(123L, 37.8044, -122.2712, readyBy)).thenReturn(99L);

    service.accept(123L, readyBy);

    assertEquals(Long.valueOf(99L), order.getAssignedCourierId());
    verify(catalog).findById(RESTAURANT_ID);
    verify(courierAssignment).scheduleDelivery(123L, 37.8044, -122.2712, readyBy);
  }
}
