package net.chrisrichardson.ftgo.orderservice.domain;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.common.PersonName;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerService;
import net.chrisrichardson.ftgo.domain.*;
import net.chrisrichardson.ftgo.orderservice.web.MenuItemIdAndQuantity;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantSnapshot;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class OrderServiceTest {

  private static final long RESTAURANT_ID = 37L;

  private final OrderRepository orders = mock(OrderRepository.class);
  private final RestaurantCatalog catalog = mock(RestaurantCatalog.class);
  private final ConsumerService consumers = mock(ConsumerService.class);
  private final CourierRepository couriers = mock(CourierRepository.class);
  private final OrderService service = new OrderService(orders, catalog, Optional.empty(), consumers,
          couriers, new DistanceOptimizedCourierAssignmentStrategy());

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

    Courier far = courierAt(37.9, -122.4);
    Courier near = courierAt(37.8044, -122.2712);
    when(couriers.findAllAvailable()).thenReturn(Arrays.asList(far, near));
    Order order = new Order(7L, RESTAURANT_ID, Collections.emptyList());
    order.setId(123L);
    LocalDateTime readyBy = LocalDateTime.now().plusHours(1);

    service.scheduleDelivery(order, readyBy);

    assertSame(near, order.getAssignedCourier());
    assertEquals(readyBy.plusMinutes(15), near.actionsForDelivery(order).stream()
            .filter(action -> action.getType() == ActionType.DROPOFF)
            .findFirst().get().getTime());
    verify(catalog).findById(RESTAURANT_ID);
  }

  private Courier courierAt(double latitude, double longitude) {
    Courier courier = new Courier(new PersonName("Test", "Courier"), new Address());
    courier.updateLocation(latitude, longitude);
    return courier;
  }
}
