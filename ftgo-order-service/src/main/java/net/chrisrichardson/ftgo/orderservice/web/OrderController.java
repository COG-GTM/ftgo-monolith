package net.chrisrichardson.ftgo.orderservice.web;

import net.chrisrichardson.ftgo.common.ErrorResponse;
import net.chrisrichardson.ftgo.domain.*;
import net.chrisrichardson.ftgo.orderservice.api.web.CreateOrderRequest;
import net.chrisrichardson.ftgo.orderservice.api.web.CreateOrderResponse;
import net.chrisrichardson.ftgo.orderservice.api.web.OrderAcceptance;
import net.chrisrichardson.ftgo.orderservice.api.web.ReviseOrderRequest;
import net.chrisrichardson.ftgo.orderservice.domain.OrderNotFoundException;
import net.chrisrichardson.ftgo.orderservice.domain.OrderService;
import net.chrisrichardson.ftgo.orderservice.web.security.FtgoRole;
import net.chrisrichardson.ftgo.orderservice.web.security.FtgoUser;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static java.util.stream.Collectors.toList;

@RestController
@RequestMapping(path = "/orders")
public class OrderController {

  private OrderService orderService;

  private OrderRepository orderRepository;


  public OrderController(OrderService orderService, OrderRepository orderRepository) {
    this.orderService = orderService;
    this.orderRepository = orderRepository;
  }

  @RequestMapping(method = RequestMethod.POST)
  public CreateOrderResponse create(@RequestBody CreateOrderRequest request, @AuthenticationPrincipal FtgoUser user) {
    long consumerId = authorizedConsumerId(user, request.getConsumerId() == 0 ? null : request.getConsumerId());
    Order order = orderService.createOrder(consumerId,
            request.getRestaurantId(),
            request.getLineItems().stream().map(x -> new MenuItemIdAndQuantity(x.getMenuItemId(), x.getQuantity())).collect(toList())
    );
    return new CreateOrderResponse(order.getId());
  }


  @RequestMapping(path = "/{orderId}", method = RequestMethod.GET)
  public ResponseEntity<GetOrderResponse> getOrder(@PathVariable long orderId, @AuthenticationPrincipal FtgoUser user) {
    try {
      Order order = findAuthorizedOrder(orderId, user, FtgoRole.CONSUMER, FtgoRole.RESTAURANT, FtgoRole.COURIER);
      return new ResponseEntity<>(makeGetOrderResponse(order), HttpStatus.OK);
    } catch (OrderNotFoundException e) {
      return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }
  }

  @RequestMapping(method = RequestMethod.GET)
  public ResponseEntity<List<GetOrderResponse>> getOrders(@RequestParam(required = false) Long consumerId, @AuthenticationPrincipal FtgoUser user) {
    List<GetOrderResponse> orders = orderRepository.findAllByConsumerId(authorizedConsumerId(user, consumerId))
            .stream()
            .map(this::makeGetOrderResponse)
            .collect(Collectors.toList());

    return new ResponseEntity<>(orders, HttpStatus.OK);
  }

  /**
   * Consumers may only act for themselves; an admin must name the consumer.
   */
  private long authorizedConsumerId(FtgoUser user, Long requestedConsumerId) {
    if (user != null && user.getRole() == FtgoRole.CONSUMER
            && (requestedConsumerId == null || requestedConsumerId.equals(user.getActorId())))
      return user.getActorId();
    if (user != null && user.getRole() == FtgoRole.ADMIN) {
      if (requestedConsumerId == null)
        throw new IllegalArgumentException("consumerId is required");
      return requestedConsumerId;
    }
    throw new OrderAccessDeniedException();
  }

  /**
   * Returns the order if the caller holds one of {@code permittedRoles} (or is an admin) and the
   * order belongs to them. Orders the caller cannot see are reported as not found.
   */
  private Order findAuthorizedOrder(long orderId, FtgoUser user, FtgoRole... permittedRoles) {
    if (user == null || !user.hasRoleOrIsAdmin(permittedRoles))
      throw new OrderAccessDeniedException();
    return orderRepository.findById(orderId)
            .filter(user::canAccess)
            .orElseThrow(() -> new OrderNotFoundException(orderId));
  }

  @ExceptionHandler(OrderAccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleAccessDenied(OrderAccessDeniedException ex, HttpServletRequest request) {
    ErrorResponse error = new ErrorResponse(HttpStatus.FORBIDDEN.value(), "Forbidden", ex.getMessage(),
            request.getRequestURI(), MDC.get("correlationId"));
    return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
  }

  private GetOrderResponse makeGetOrderResponse(Order order) {
    List<Action> courierActions = order.getAssignedCourier() == null
            ? null
            : order.getAssignedCourier().actionsForDelivery(order);

    LocalDateTime estimatedDelivery = null;
    if (courierActions != null) {
      estimatedDelivery = courierActions.stream()
              .filter(a -> a.getType() == ActionType.DROPOFF)
              .map(Action::getTime)
              .findFirst()
              .orElse(null);
    }

    return new GetOrderResponse(order.getId(),
            order.getOrderState().name(),
            order.getOrderTotal(),
            order.getRestaurant().getName(),
            order.getAssignedCourier() == null ? null : order.getAssignedCourier().getId(),
            courierActions,
            estimatedDelivery
    );
  }

  @RequestMapping(path = "/{orderId}/cancel", method = RequestMethod.POST)
  public ResponseEntity<GetOrderResponse> cancel(@PathVariable long orderId, @AuthenticationPrincipal FtgoUser user) {
    try {
      findAuthorizedOrder(orderId, user, FtgoRole.CONSUMER);
      Order order = orderService.cancel(orderId);
      return new ResponseEntity<>(makeGetOrderResponse(order), HttpStatus.OK);
    } catch (OrderNotFoundException e) {
      return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }
  }

  @RequestMapping(path = "/{orderId}/revise", method = RequestMethod.POST)
  public ResponseEntity<GetOrderResponse> revise(@PathVariable long orderId, @RequestBody ReviseOrderRequest request, @AuthenticationPrincipal FtgoUser user) {
    try {
      findAuthorizedOrder(orderId, user, FtgoRole.CONSUMER);
      Order order = orderService.reviseOrder(orderId, new OrderRevision(Optional.empty(), request.getRevisedLineItemQuantities()));
      return new ResponseEntity<>(makeGetOrderResponse(order), HttpStatus.OK);
    } catch (OrderNotFoundException e) {
      return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }
  }

  @RequestMapping(path="/{orderId}/accept", method= RequestMethod.POST)
  public ResponseEntity<String> accept(@PathVariable long orderId, @RequestBody OrderAcceptance orderAcceptance, @AuthenticationPrincipal FtgoUser user) {
    findAuthorizedOrder(orderId, user, FtgoRole.RESTAURANT);
    orderService.accept(orderId, orderAcceptance.getReadyBy());
    return new ResponseEntity<>(HttpStatus.OK);
  }

  @RequestMapping(path="/{orderId}/preparing", method= RequestMethod.POST)
  public ResponseEntity<String> preparing(@PathVariable long orderId, @AuthenticationPrincipal FtgoUser user) {
    findAuthorizedOrder(orderId, user, FtgoRole.RESTAURANT);
    orderService.notePreparing(orderId);
    return new ResponseEntity<>(HttpStatus.OK);
  }

  @RequestMapping(path="/{orderId}/ready", method= RequestMethod.POST)
  public ResponseEntity<String> ready(@PathVariable long orderId, @AuthenticationPrincipal FtgoUser user) {
    findAuthorizedOrder(orderId, user, FtgoRole.RESTAURANT);
    orderService.noteReadyForPickup(orderId);
    return new ResponseEntity<>(HttpStatus.OK);
  }

  @RequestMapping(path="/{orderId}/pickedup", method= RequestMethod.POST)
  public ResponseEntity<String> pickedup(@PathVariable long orderId, @AuthenticationPrincipal FtgoUser user) {
    findAuthorizedOrder(orderId, user, FtgoRole.COURIER);
    orderService.notePickedUp(orderId);
    return new ResponseEntity<>(HttpStatus.OK);
  }

  @RequestMapping(path="/{orderId}/delivered", method= RequestMethod.POST)
  public ResponseEntity<String> delivered(@PathVariable long orderId, @AuthenticationPrincipal FtgoUser user) {
    findAuthorizedOrder(orderId, user, FtgoRole.COURIER);
    orderService.noteDelivered(orderId);
    return new ResponseEntity<>(HttpStatus.OK);
  }

}
