package net.chrisrichardson.ftgo.consumerservice.api.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GetConsumerResponseTest {

  @Test
  public void roundTripsTheWireContract() throws Exception {
    ObjectMapper mapper = new ObjectMapper();
    String json = "{\"consumerId\":42,\"name\":{\"firstName\":\"Casey\",\"lastName\":\"Consumer\"}}";

    GetConsumerResponse response = mapper.readValue(json, GetConsumerResponse.class);

    assertEquals(42L, response.getConsumerId());
    assertEquals("Casey", response.getName().getFirstName());
    assertEquals("Consumer", response.getName().getLastName());
    assertEquals(json, mapper.writeValueAsString(response));
  }
}
