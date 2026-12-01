package net.chrisrichardson.ftgo.endtoendtests;

import com.jayway.restassured.response.Response;
import com.jayway.restassured.specification.RequestSpecification;
import io.eventuate.util.test.async.Eventually;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static com.jayway.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.CoreMatchers.equalTo;

public class MonolithBehaviorTests {

  private static final String MISSING_ID = "-1";
  private static final String RESTAURANT_NAME = "Characterization Kitchen";
  private static final String ADDRESS = "{\"street1\":\"1 High Street\",\"street2\":null,"
          + "\"city\":\"Oakland\",\"state\":\"CA\",\"zip\":\"94619\"}";
  private static final String CORRELATION_HEADER = "X-Correlation-ID";
  private static final String CORRELATION_ID = "monolith-characterization";
  private static final String[] ORDER_FIELDS = {
          "orderId", "state", "orderTotal", "restaurantName",
          "assignedCourier", "courierActions", "estimatedDeliveryTime"
  };

  @Test
  public void consumerCreateAndReadUseDifferentIds() {
    String consumer = "/consumers/" + createConsumer();

    Response response = get(consumer);
    assertFields(response, "consumerId", "name");
    response.then()
            .body("consumerId", equalTo(0))
            .body("name.firstName", equalTo("Casey"))
            .body("name.lastName", equalTo("Consumer"));
    assertThat(response.jsonPath().getMap("name")).containsOnlyKeys("firstName", "lastName");
    assertEmpty(request().get("/consumers/" + MISSING_ID), 404);
  }

  @Test
  public void restaurantAcceptsMenuOnCreateButReturnsOnlyIdAndNameOnRead() {
    int restaurantId = createRestaurant();
    Response restaurant = get("/restaurants/" + restaurantId);
    assertFields(restaurant, "id", "name");
    restaurant.then().body("id", equalTo(restaurantId)).body("name", equalTo(RESTAURANT_NAME));
    assertEmpty(request().get("/restaurants/" + MISSING_ID), 404);

    int consumerId = createConsumer();
    int orderId = createOrder(consumerId, restaurantId);
    assertUnassignedOrder(get("/orders/" + orderId), orderId, "APPROVED", "24.68");
    assertError(post("/orders", orderBody(consumerId, restaurantId, "unknown")),
            "/orders", 500, "Internal Server Error", "An unexpected error occurred");
  }

  @Test
  public void courierAvailabilityAndLocationAreVisibleInTheDashboardReads() {
    int courierId = createCourier();
    String courier = "/couriers/" + courierId;

    Response initial = get(courier);
    assertFields(initial, "id", "name", "address", "plan", "available", "currentLatitude",
            "currentLongitude", "lastLocationUpdate", "activeDeliveryCount");
    initial.then().body("id", equalTo(courierId));
    assertThat(initial.jsonPath().getMap("name")).containsOnlyKeys("firstName", "lastName")
            .containsEntry("firstName", "Casey").containsEntry("lastName", "Courier");
    assertThat(initial.jsonPath().getMap("address"))
            .containsOnlyKeys("street1", "street2", "city", "state", "zip", "latitude", "longitude")
            .containsEntry("street1", "1 High Street").containsEntry("city", "Oakland")
            .containsEntry("state", "CA").containsEntry("zip", "94619")
            .containsEntry("street2", null).containsEntry("latitude", null).containsEntry("longitude", null);
    assertThat(initial.jsonPath().getMap("plan")).containsOnlyKeys("actions");
    assertThat(initial.jsonPath().getList("plan.actions")).isEmpty();
    assertCourierAvailability(courier, courierId, false);

    try {
      setAvailability(courier, true);
      assertCourierAvailability(courier, courierId, true);
      assertEmpty(post(courier + "/location", "{\"latitude\":37.75,\"longitude\":-122.25}"), 200);
      Response workload = get(courier + "/workload");
      workload.then().body("currentLatitude", equalTo(37.75f)).body("currentLongitude", equalTo(-122.25f));
      LocalDateTime.parse(workload.jsonPath().getString("lastLocationUpdate"));
    } finally {
      setAvailability(courier, false);
    }
    assertCourierAvailability(courier, courierId, false);

    String missingCourier = "/couriers/" + MISSING_ID;
    assertError(request().get(missingCourier), missingCourier, 500,
            "Internal Server Error", "An unexpected error occurred");
    assertError(post(missingCourier + "/location", "{\"latitude\":37.75,\"longitude\":-122.25}"),
            missingCourier + "/location", 404, "Not Found", "Courier not found: " + MISSING_ID);
  }

  @Test
  public void orderLifecycleReturnsEveryStateAndKeepsItsDeliveryPlan() {
    int consumerId = createConsumer();
    String history = "/orders?consumerId=" + consumerId;
    assertThat(get(history).jsonPath().getList("$")).isEmpty();
    int restaurantId = createRestaurant();
    int orderId = createOrder(consumerId, restaurantId);
    int otherConsumerId = createConsumer();
    int otherOrderId = createOrder(otherConsumerId, restaurantId);
    String order = "/orders/" + orderId;
    Eventually.eventually(() -> {
      Response approved = get(order);
      assertUnassignedOrder(approved, orderId, "APPROVED", "24.68");
      assertThat(get(history).jsonPath().getList("$")).containsExactly(approved.jsonPath().getMap("$"));
      assertThat(get("/orders?consumerId=" + otherConsumerId).jsonPath().getList("orderId"))
              .containsExactly(otherOrderId);
    });
    assertError(request().post(order + "/ready"), order + "/ready", 409,
            "State Transition Error", "current state: APPROVED");
    assertUnassignedOrder(get(order), orderId, "APPROVED", "24.68");

    String courier = "/couriers/" + createCourier();
    try {
      setAvailability(courier, true);
      LocalDateTime readyBy = LocalDateTime.now().plusHours(9).withNano(0);
      LocalDateTime eta = readyBy.plusMinutes(30);
      assertEmpty(post(order + "/accept", "{\"readyBy\":\"" + readyBy + "\"}"), 200);
      Response accepted = get(order);
      assertOrder(accepted, orderId, "ACCEPTED", "24.68");
      int assignedCourier = accepted.jsonPath().getInt("assignedCourier");
      assertThat(assignedCourier).isPositive();
      assertDeliveryPlan(accepted, assignedCourier, eta);
      String assignedCourierPath = "/couriers/" + assignedCourier;
      Response courierDetails = get(assignedCourierPath);
      List<Map<String, Object>> courierActions = courierDetails.jsonPath().getList("plan.actions");
      assertThat(courierActions).containsAll(accepted.jsonPath().getList("courierActions"));
      int plannedPickups = (int) courierActions.stream().filter(action -> "PICKUP".equals(action.get("type"))).count();
      assertThat(plannedPickups).isPositive();
      courierDetails.then().body("activeDeliveryCount", equalTo(plannedPickups));
      get(assignedCourierPath + "/workload").then()
              .body("courierId", equalTo(assignedCourier))
              .body("activeDeliveries", equalTo(plannedPickups));

      assertTransition(order, orderId, "preparing", "PREPARING", assignedCourier, eta);
      assertTransition(order, orderId, "ready", "READY_FOR_PICKUP", assignedCourier, eta);
      assertTransition(order, orderId, "pickedup", "PICKED_UP", assignedCourier, eta);
      assertTransition(order, orderId, "delivered", "DELIVERED", assignedCourier, eta);
    } finally {
      setAvailability(courier, false);
    }
  }

  @Test
  public void reviseAndCancelReturnTheUpdatedOrder() {
    int orderId = createOrder(createConsumer(), createRestaurant());
    String order = "/orders/" + orderId;
    assertUnassignedOrder(post(order + "/revise", "{\"revisedLineItemQuantities\":{\"soup\":3}}"),
            orderId, "APPROVED", "37.02");
    assertUnassignedOrder(get(order), orderId, "APPROVED", "37.02");
    assertUnassignedOrder(request().post(order + "/cancel"), orderId, "CANCELLED", "37.02");
    assertUnassignedOrder(get(order), orderId, "CANCELLED", "37.02");

    String missingOrder = "/orders/" + MISSING_ID;
    assertEmpty(request().get(missingOrder), 404);
    assertEmpty(request().post(missingOrder + "/cancel"), 404);
    assertEmpty(post(missingOrder + "/revise", "{\"revisedLineItemQuantities\":{\"soup\":3}}"), 404);
  }

  private static void assertTransition(String order, int orderId, String action, String state,
                                       int courierId, LocalDateTime eta) {
    assertEmpty(request().post(order + "/" + action), 200);
    Response updated = get(order);
    assertOrder(updated, orderId, state, "24.68");
    assertDeliveryPlan(updated, courierId, eta);
  }

  private static void assertOrder(Response response, int orderId, String state, String total) {
    assertFields(response, ORDER_FIELDS);
    response.then().body("orderId", equalTo(orderId)).body("state", equalTo(state))
            .body("orderTotal", equalTo(total)).body("restaurantName", equalTo(RESTAURANT_NAME));
  }

  private static void assertUnassignedOrder(Response response, int orderId, String state, String total) {
    assertOrder(response, orderId, state, total);
    assertThat(response.jsonPath().getMap("$")).containsEntry("assignedCourier", null)
            .containsEntry("courierActions", null).containsEntry("estimatedDeliveryTime", null);
  }

  private static void assertDeliveryPlan(Response response, int courierId, LocalDateTime eta) {
    response.then().body("assignedCourier", equalTo(courierId));
    List<Map<String, Object>> actions = response.jsonPath().getList("courierActions");
    assertThat(actions).hasSize(2);
    assertThat(actions.get(0)).containsOnlyKeys("type", "time")
            .containsEntry("type", "PICKUP").containsEntry("time", null);
    assertThat(actions.get(1)).containsOnlyKeys("type", "time").containsEntry("type", "DROPOFF");
    assertThat(LocalDateTime.parse((String) actions.get(1).get("time"))).isEqualTo(eta);
    assertThat(response.jsonPath().getString("estimatedDeliveryTime")).isEqualTo(actions.get(1).get("time"));
  }

  private static void assertCourierAvailability(String courier, int courierId, boolean available) {
    get(courier).then().body("available", equalTo(available)).body("activeDeliveryCount", equalTo(0));
    Response workload = get(courier + "/workload");
    assertFields(workload, "courierId", "activeDeliveries", "available",
            "currentLatitude", "currentLongitude", "lastLocationUpdate");
    workload.then().body("courierId", equalTo(courierId)).body("available", equalTo(available))
            .body("activeDeliveries", equalTo(0));
  }

  private static void assertError(Response response, String path, int status, String error, String message) {
    response.then().statusCode(status).contentType("application/json")
            .header(CORRELATION_HEADER, CORRELATION_ID)
            .body("status", equalTo(status)).body("error", equalTo(error)).body("message", equalTo(message))
            .body("path", equalTo(path)).body("correlationId", equalTo(CORRELATION_ID));
    assertThat(response.jsonPath().getMap("$"))
            .containsOnlyKeys("timestamp", "status", "error", "message", "path", "correlationId");
    LocalDateTime.parse(response.jsonPath().getString("timestamp"));
  }

  private static void assertFields(Response response, String... fields) {
    response.then().statusCode(200).contentType("application/json");
    assertThat(response.jsonPath().getMap("$")).containsOnlyKeys(fields);
  }

  private static void assertEmpty(Response response, int status) {
    response.then().statusCode(status).body(equalTo(""));
  }

  private static int createConsumer() {
    return createdId(post("/consumers", "{\"name\":{\"firstName\":\"Casey\",\"lastName\":\"Consumer\"}}"),
            "consumerId");
  }

  private static int createRestaurant() {
    return createdId(post("/restaurants", "{\"name\":\"" + RESTAURANT_NAME + "\",\"address\":" + ADDRESS
            + ",\"menu\":{\"menuItemDTOs\":[{\"id\":\"soup\",\"name\":\"Soup\",\"price\":\"12.34\"}]}}"), "id");
  }

  private static int createCourier() {
    return createdId(post("/couriers", "{\"name\":{\"firstName\":\"Casey\",\"lastName\":\"Courier\"},"
            + "\"address\":" + ADDRESS + "}"), "id");
  }

  private static void setAvailability(String courier, boolean available) {
    assertEmpty(post(courier + "/availability", "{\"available\":" + available + "}"), 200);
  }

  private static int createOrder(int consumerId, int restaurantId) {
    return createdId(post("/orders", orderBody(consumerId, restaurantId, "soup")), "orderId");
  }

  private static String orderBody(int consumerId, int restaurantId, String menuItemId) {
    return "{\"consumerId\":" + consumerId + ",\"restaurantId\":" + restaurantId
            + ",\"lineItems\":[{\"menuItemId\":\"" + menuItemId + "\",\"quantity\":2}]}";
  }

  private static int createdId(Response response, String field) {
    assertFields(response, field);
    Object id = response.jsonPath().get(field);
    assertThat(id).isInstanceOf(Number.class);
    int value = ((Number) id).intValue();
    assertThat(value).isPositive();
    return value;
  }

  private static Response get(String path) {
    Response response = request().get(path);
    response.then().statusCode(200).contentType("application/json");
    return response;
  }

  private static Response post(String path, String json) {
    return request().contentType("application/json").body(json).post(path);
  }

  private static RequestSpecification request() {
    String host = System.getenv("DOCKER_HOST_IP");
    assertThat(host).as("DOCKER_HOST_IP").isNotBlank();
    return given().baseUri("http://" + host).port(8081).header(CORRELATION_HEADER, CORRELATION_ID);
  }
}
