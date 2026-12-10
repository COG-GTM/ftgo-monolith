package net.chrisrichardson.ftgo.orderservice.domain;

import io.micrometer.core.instrument.MeterRegistry;
import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.domain.*;
import net.chrisrichardson.ftgo.orderservice.web.MenuItemIdAndQuantity;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantSnapshot;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static java.util.stream.Collectors.toList;

@Transactional
public class OrderService {

  private OrderRepository orderRepository;

  private RestaurantCatalog restaurantCatalog;

  private Optional<MeterRegistry> meterRegistry;

  private final ConsumerValidation consumerValidation;
  private CourierAssignment courierAssignment;

  public OrderService(OrderRepository orderRepository,
                      RestaurantCatalog restaurantCatalog,
                      Optional<MeterRegistry> meterRegistry,
                      ConsumerValidation consumerValidation,
                      CourierAssignment courierAssignment) {

    this.orderRepository = orderRepository;
    this.restaurantCatalog = restaurantCatalog;
    this.meterRegistry = meterRegistry;
    this.consumerValidation = consumerValidation;
    this.courierAssignment = courierAssignment;
  }

  @Transactional
  public Order createOrder(long consumerId, long restaurantId,
                           List<MenuItemIdAndQuantity> lineItems) {
    RestaurantSnapshot restaurant = restaurantCatalog.findById(restaurantId)
            .orElseThrow(() -> new RestaurantNotFoundException(restaurantId));

    List<OrderLineItem> orderLineItems = makeOrderLineItems(lineItems, restaurant);

    Order order = new Order(consumerId, restaurantId, orderLineItems);

    consumerValidation.validateOrderForConsumer(consumerId, order.getOrderTotal());

    // TODO - charge a credit card too

    orderRepository.save(order);

    meterRegistry.ifPresent(mr1 -> mr1.counter("approved_orders").increment());

    meterRegistry.ifPresent(mr -> mr.counter("placed_orders").increment());

    return order;
  }

  private List<OrderLineItem> makeOrderLineItems(List<MenuItemIdAndQuantity> lineItems, RestaurantSnapshot restaurant) {
    return lineItems.stream().map(li -> {
      RestaurantSnapshot.MenuItem om = restaurant.findMenuItem(li.getMenuItemId())
              .orElseThrow(() -> new InvalidMenuItemIdException(li.getMenuItemId()));
      return new OrderLineItem(li.getMenuItemId(), om.getName(), om.getPrice(), li.getQuantity());
    }).collect(toList());
  }

  @Transactional
  public Order cancel(Long orderId) {
    Order order = tryToFindOrder(orderId);

    order.cancel();

    return order;
  }

  @Transactional
  public Order reviseOrder(long orderId, OrderRevision orderRevision) {
    Order order = tryToFindOrder(orderId);
    order.revise(orderRevision);
    return order;
  }

  public void accept(long orderId, LocalDateTime readyBy) {
    Order order = tryToFindOrder(orderId);
    order.acceptTicket(readyBy);
    Address pickup = Optional.ofNullable(order.getRestaurantId())
            .flatMap(restaurantCatalog::findById)
            .map(RestaurantSnapshot::getPickupAddress)
            .orElse(null);
    order.schedule(courierAssignment.scheduleDelivery(orderId,
            pickup == null ? null : pickup.getLatitude(), pickup == null ? null : pickup.getLongitude(), readyBy));
    meterRegistry.ifPresent(mr -> mr.counter("courier_assignments").increment());
  }

  private Order tryToFindOrder(Long orderId) {
    return orderRepository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
  }

  @Transactional
  public void notePreparing(long orderId) {
    Order order = tryToFindOrder(orderId);
    order.notePreparing();
  }

  @Transactional
  public void noteReadyForPickup(long orderId) {
    Order order = tryToFindOrder(orderId);
    order.noteReadyForPickup();
  }

  @Transactional
  public void notePickedUp(long orderId) {
    Order order = tryToFindOrder(orderId);
    order.notePickedUp();
  }

  @Transactional
  public void noteDelivered(long orderId) {
    Order order = tryToFindOrder(orderId);
    order.noteDelivered();
  }
}
