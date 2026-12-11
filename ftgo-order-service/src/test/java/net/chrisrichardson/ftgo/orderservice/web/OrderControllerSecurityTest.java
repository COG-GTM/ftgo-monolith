package net.chrisrichardson.ftgo.orderservice.web;

import net.chrisrichardson.ftgo.domain.Courier;
import net.chrisrichardson.ftgo.domain.Order;
import net.chrisrichardson.ftgo.domain.OrderRepository;
import net.chrisrichardson.ftgo.domain.Restaurant;
import net.chrisrichardson.ftgo.domain.RestaurantMenu;
import net.chrisrichardson.ftgo.orderservice.domain.OrderNotFoundException;
import net.chrisrichardson.ftgo.orderservice.domain.OrderService;
import net.chrisrichardson.ftgo.orderservice.web.security.FtgoRole;
import net.chrisrichardson.ftgo.orderservice.web.security.FtgoUser;
import net.chrisrichardson.ftgo.orderservice.web.security.OrderSecurityConfiguration;
import net.chrisrichardson.ftgo.orderservice.web.security.OrderSecurityProperties;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.Collections;
import java.util.Optional;

import static net.chrisrichardson.ftgo.orderservice.OrderDetailsMother.CHICKEN_VINDALOO_ORDER;
import static net.chrisrichardson.ftgo.orderservice.OrderDetailsMother.CONSUMER_ID;
import static net.chrisrichardson.ftgo.orderservice.OrderDetailsMother.ORDER_ID;
import static net.chrisrichardson.ftgo.orderservice.OrderDetailsMother.chickenVindalooLineItems;
import static net.chrisrichardson.ftgo.orderservice.RestaurantMother.AJANTA_ID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringRunner.class)
@WebMvcTest
@TestPropertySource(properties = {
        "ftgo.security.users[0].username=test-consumer",
        "ftgo.security.users[0].password={noop}${random.uuid}",
        "ftgo.security.users[0].role=CONSUMER",
        "ftgo.security.users[0].actor-id=1511300065921"
})
public class OrderControllerSecurityTest {

  private static final long COURIER_ID = 7L;
  private static final long ORDER_WITH_COURIER_ID = 100L;

  @Configuration
  @Import({OrderController.class, OrderSecurityConfiguration.class, OrderNotFoundAdvice.class})
  static class Config {
  }

  @ControllerAdvice
  static class OrderNotFoundAdvice {
    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<Void> handle() {
      return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }
  }

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private OrderSecurityProperties securityProperties;

  @MockBean
  private OrderService orderService;

  @MockBean
  private OrderRepository orderRepository;

  private final FtgoUser owner = new FtgoUser("owner", "unused", FtgoRole.CONSUMER, CONSUMER_ID);
  private final FtgoUser otherConsumer = new FtgoUser("other", "unused", FtgoRole.CONSUMER, CONSUMER_ID + 1);
  private final FtgoUser restaurant = new FtgoUser("restaurant", "unused", FtgoRole.RESTAURANT, AJANTA_ID);
  private final FtgoUser otherRestaurant = new FtgoUser("other-restaurant", "unused", FtgoRole.RESTAURANT, AJANTA_ID + 1);
  private final FtgoUser assignedCourier = new FtgoUser("courier", "unused", FtgoRole.COURIER, COURIER_ID);
  private final FtgoUser otherCourier = new FtgoUser("other-courier", "unused", FtgoRole.COURIER, COURIER_ID + 1);
  private final FtgoUser admin = new FtgoUser("admin", "unused", FtgoRole.ADMIN, null);

  @Before
  public void setUp() {
    Courier courier = mock(Courier.class);
    when(courier.getId()).thenReturn(COURIER_ID);
    Order orderWithCourier = new Order(CONSUMER_ID, new Restaurant(AJANTA_ID, "", new RestaurantMenu(Collections.emptyList())),
            chickenVindalooLineItems());
    orderWithCourier.setId(ORDER_WITH_COURIER_ID);
    orderWithCourier.schedule(courier);

    when(orderRepository.findById(ORDER_ID)).thenReturn(Optional.of(CHICKEN_VINDALOO_ORDER));
    when(orderRepository.findById(ORDER_WITH_COURIER_ID)).thenReturn(Optional.of(orderWithCourier));
    when(orderRepository.findAllByConsumerId(anyLong())).thenReturn(Collections.emptyList());
    when(orderService.cancel(anyLong())).thenReturn(CHICKEN_VINDALOO_ORDER);
    when(orderService.createOrder(anyLong(), anyLong(), any())).thenReturn(CHICKEN_VINDALOO_ORDER);
  }

  @Test
  public void shouldRejectUnauthenticatedRequests() throws Exception {
    mockMvc.perform(get("/orders/" + ORDER_ID)).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/orders").param("consumerId", Long.toString(CONSUMER_ID))).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/orders/" + ORDER_ID + "/cancel")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/orders/" + ORDER_ID + "/delivered")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/orders/" + ORDER_ID + "/revise").contentType(MediaType.APPLICATION_JSON)
            .content("{\"revisedLineItemQuantities\":{\"1\":10}}")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON)
            .content(createOrderJson(CONSUMER_ID))).andExpect(status().isUnauthorized());

    verifyZeroInteractions(orderService, orderRepository);
  }

  @Test
  public void shouldRejectBadCredentials() throws Exception {
    mockMvc.perform(get("/orders/" + ORDER_ID).with(httpBasic("test-consumer", "wrong")))
            .andExpect(status().isUnauthorized());
  }

  @Test
  public void shouldNotApplyOrderAuthenticationToOtherPaths() throws Exception {
    mockMvc.perform(get("/not-an-order-path").with(httpBasic("test-consumer", "wrong")))
            .andExpect(status().isNotFound());
  }

  @Test
  public void shouldAuthenticateConfiguredUserWithHttpBasic() throws Exception {
    String password = securityProperties.getUsers().get(0).getPassword().substring("{noop}".length());
    mockMvc.perform(get("/orders/" + ORDER_ID).with(httpBasic("test-consumer", password)))
            .andExpect(status().isOk());
  }

  @Test
  public void shouldOnlyShowOrderToItsConsumerRestaurantCourierOrAdmin() throws Exception {
    mockMvc.perform(get("/orders/" + ORDER_ID).with(user(owner))).andExpect(status().isOk());
    mockMvc.perform(get("/orders/" + ORDER_ID).with(user(restaurant))).andExpect(status().isOk());
    mockMvc.perform(get("/orders/" + ORDER_ID).with(user(admin))).andExpect(status().isOk());
    mockMvc.perform(get("/orders/" + ORDER_WITH_COURIER_ID).with(user(assignedCourier))).andExpect(status().isOk());

    mockMvc.perform(get("/orders/" + ORDER_ID).with(user(otherConsumer))).andExpect(status().isNotFound());
    mockMvc.perform(get("/orders/" + ORDER_ID).with(user(otherRestaurant))).andExpect(status().isNotFound());
    mockMvc.perform(get("/orders/" + ORDER_WITH_COURIER_ID).with(user(otherCourier))).andExpect(status().isNotFound());
  }

  @Test
  public void shouldOnlyListTheCallersOwnOrders() throws Exception {
    mockMvc.perform(get("/orders").param("consumerId", Long.toString(CONSUMER_ID + 1)).with(user(owner)))
            .andExpect(status().isForbidden());
    mockMvc.perform(get("/orders").param("consumerId", Long.toString(CONSUMER_ID)).with(user(restaurant)))
            .andExpect(status().isForbidden());
    verify(orderRepository, never()).findAllByConsumerId(anyLong());

    mockMvc.perform(get("/orders").with(user(owner))).andExpect(status().isOk());
    verify(orderRepository).findAllByConsumerId(CONSUMER_ID);
  }

  @Test
  public void shouldNotCreateOrdersForAnotherConsumer() throws Exception {
    mockMvc.perform(post("/orders").with(user(otherConsumer)).contentType(MediaType.APPLICATION_JSON)
            .content(createOrderJson(CONSUMER_ID))).andExpect(status().isForbidden());
    verify(orderService, never()).createOrder(anyLong(), anyLong(), any());

    mockMvc.perform(post("/orders").with(user(owner)).contentType(MediaType.APPLICATION_JSON)
            .content(createOrderJson(CONSUMER_ID))).andExpect(status().isOk());
    verify(orderService).createOrder(eq(CONSUMER_ID), eq(AJANTA_ID), any());
  }

  @Test
  public void shouldOnlyLetTheOwningConsumerCancelOrRevise() throws Exception {
    mockMvc.perform(post("/orders/" + ORDER_ID + "/cancel").with(user(otherConsumer))).andExpect(status().isNotFound());
    mockMvc.perform(post("/orders/" + ORDER_ID + "/cancel").with(user(restaurant))).andExpect(status().isForbidden());
    mockMvc.perform(post("/orders/" + ORDER_ID + "/revise").with(user(otherConsumer)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"revisedLineItemQuantities\":{\"1\":10}}")).andExpect(status().isNotFound());
    verify(orderService, never()).cancel(anyLong());
    verify(orderService, never()).reviseOrder(anyLong(), any());

    mockMvc.perform(post("/orders/" + ORDER_ID + "/cancel").with(user(owner))).andExpect(status().isOk());
    verify(orderService).cancel(ORDER_ID);
  }

  @Test
  public void shouldOnlyLetTheOrdersRestaurantDriveKitchenTransitions() throws Exception {
    for (String transition : new String[]{"preparing", "ready"}) {
      mockMvc.perform(post("/orders/" + ORDER_ID + "/" + transition).with(user(owner))).andExpect(status().isForbidden());
      mockMvc.perform(post("/orders/" + ORDER_ID + "/" + transition).with(user(otherRestaurant))).andExpect(status().isNotFound());
    }
    mockMvc.perform(post("/orders/" + ORDER_ID + "/accept").with(user(otherRestaurant)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"readyBy\":\"2030-01-01T12:00:00\"}")).andExpect(status().isNotFound());
    verify(orderService, never()).notePreparing(anyLong());
    verify(orderService, never()).noteReadyForPickup(anyLong());
    verify(orderService, never()).accept(anyLong(), any());

    mockMvc.perform(post("/orders/" + ORDER_ID + "/preparing").with(user(restaurant))).andExpect(status().isOk());
    verify(orderService).notePreparing(ORDER_ID);
  }

  @Test
  public void shouldOnlyLetTheAssignedCourierDriveDeliveryTransitions() throws Exception {
    for (String transition : new String[]{"pickedup", "delivered"}) {
      mockMvc.perform(post("/orders/" + ORDER_WITH_COURIER_ID + "/" + transition).with(user(owner))).andExpect(status().isForbidden());
      mockMvc.perform(post("/orders/" + ORDER_WITH_COURIER_ID + "/" + transition).with(user(restaurant))).andExpect(status().isForbidden());
      mockMvc.perform(post("/orders/" + ORDER_WITH_COURIER_ID + "/" + transition).with(user(otherCourier))).andExpect(status().isNotFound());
    }
    verify(orderService, never()).notePickedUp(anyLong());
    verify(orderService, never()).noteDelivered(anyLong());

    mockMvc.perform(post("/orders/" + ORDER_WITH_COURIER_ID + "/delivered").with(user(assignedCourier))).andExpect(status().isOk());
    verify(orderService).noteDelivered(ORDER_WITH_COURIER_ID);
  }

  private String createOrderJson(long consumerId) {
    return "{\"consumerId\":" + consumerId + ",\"restaurantId\":" + AJANTA_ID
            + ",\"lineItems\":[{\"menuItemId\":\"1\",\"quantity\":5}]}";
  }
}
