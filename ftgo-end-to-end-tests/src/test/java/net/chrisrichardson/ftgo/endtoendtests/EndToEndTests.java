package net.chrisrichardson.ftgo.endtoendtests;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.chrisrichardson.ftgo.endtoendtests.common.AbstractEndToEndTests;
import org.junit.Test;

import static com.jayway.restassured.RestAssured.given;
import static org.junit.Assert.assertEquals;

public class EndToEndTests extends AbstractEndToEndTests  {

  private String host = System.getenv("DOCKER_HOST_IP");
  private int applicationPort = 8081;

  @Override
  public String getHost() {
    return host;
  }

  @Override
  public int getApplicationPort() {
    return applicationPort;
  }

  @Test
  public void swaggerKeepsTheOriginalModelReferences() throws Exception {
    String body = given().baseUri("http://" + getHost()).port(getApplicationPort())
            .get("/v2/api-docs").then().statusCode(200).extract().asString();
    JsonNode swagger = new ObjectMapper().readTree(body);

    assertEquals("#/definitions/Courier", swagger.at("/paths/~1couriers~1{courierId}/get/responses/200/schema/$ref").asText());
    assertEquals("#/definitions/ApiRequestLog", swagger.at("/paths/~1api~1tracking~1logs/get/responses/200/schema/items/$ref").asText());
    assertEquals("#/definitions/PersonName", swagger.at("/definitions/Courier/properties/name/$ref").asText());
    assertEquals("#/definitions/PersonName", swagger.at("/definitions/GetConsumerResponse/properties/name/$ref").asText());
    assertEquals("#/definitions/Action", swagger.at("/definitions/Plan/properties/actions/items/$ref").asText());
    assertEquals("#/definitions/Action", swagger.at("/definitions/GetOrderResponse/properties/courierActions/items/$ref").asText());
    assertEquals("string", swagger.at("/definitions/GetOrderResponse/properties/orderTotal/type").asText());
    assertEquals("[\"PICKUP\",\"DROPOFF\"]", swagger.at("/definitions/Action/properties/type/enum").toString());
  }
}
