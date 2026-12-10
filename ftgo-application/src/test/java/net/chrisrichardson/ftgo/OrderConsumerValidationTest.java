package net.chrisrichardson.ftgo;

import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerNotFoundException;
import net.chrisrichardson.ftgo.domain.CourierAssignmentStrategy;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import net.chrisrichardson.ftgo.domain.MenuItem;
import net.chrisrichardson.ftgo.domain.Order;
import net.chrisrichardson.ftgo.domain.OrderRepository;
import net.chrisrichardson.ftgo.domain.Restaurant;
import net.chrisrichardson.ftgo.domain.RestaurantMenu;
import net.chrisrichardson.ftgo.domain.RestaurantRepository;
import net.chrisrichardson.ftgo.orderservice.domain.OrderService;
import net.chrisrichardson.ftgo.orderservice.web.MenuItemIdAndQuantity;
import org.junit.Test;

import java.util.Optional;

import static java.util.Collections.singletonList;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class OrderConsumerValidationTest {

  @Test
  public void propagatesUnknownConsumerWithoutSavingOrder() {
    long consumerId = 1L;
    long restaurantId = 2L;
    Money price = new Money("12.34");
    Restaurant restaurant = new Restaurant(restaurantId, "Kitchen",
            new RestaurantMenu(singletonList(new MenuItem("soup", "Soup", price))));
    RestaurantRepository restaurantRepository = mock(RestaurantRepository.class);
    when(restaurantRepository.findById(restaurantId)).thenReturn(Optional.of(restaurant));

    ConsumerValidation consumerValidation = mock(ConsumerValidation.class);
    ConsumerNotFoundException rejection = new ConsumerNotFoundException();
    doThrow(rejection).when(consumerValidation).validateOrderForConsumer(consumerId, price.multiply(2));

    OrderRepository orderRepository = mock(OrderRepository.class);
    OrderService orderService = new OrderService(orderRepository, restaurantRepository, Optional.empty(),
            consumerValidation, mock(CourierRepository.class), mock(CourierAssignmentStrategy.class));

    try {
      orderService.createOrder(consumerId, restaurantId, singletonList(new MenuItemIdAndQuantity("soup", 2)));
      fail("Expected the consumer validation exception to propagate");
    } catch (ConsumerNotFoundException ex) {
      assertSame(rejection, ex);
    }

    verify(orderRepository, never()).save(any(Order.class));
  }
}
