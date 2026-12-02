package net.chrisrichardson.ftgo.common.tracking;

import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class ApiTrackingControllerTest {

  @Test
  public void returnsTheSameLogShapeFromEveryEndpoint() throws Exception {
    ApiRequestLog log = new ApiRequestLog("tracking-test", "GET", "/orders", null, "127.0.0.1", "fixture");
    ReflectionTestUtils.setField(log, "id", 42L);
    ReflectionTestUtils.setField(log, "requestTimestamp", LocalDateTime.parse("2030-01-02T12:34:56"));
    log.complete(404, 25L);
    ApiRequestLogRepository repository = mock(ApiRequestLogRepository.class);
    when(repository.findRecentLogs(any(LocalDateTime.class))).thenReturn(Collections.singletonList(log));
    when(repository.findErrorsSince(any(LocalDateTime.class))).thenReturn(Collections.singletonList(log));
    when(repository.findByRequestUri("/orders")).thenReturn(Collections.singletonList(log));
    when(repository.findByCorrelationId("tracking-test")).thenReturn(log);

    MockMvc mvc = MockMvcBuilders.standaloneSetup(new ApiTrackingController(repository))
            .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                    .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build()))
            .build();
    String entry = "{\"id\":42,\"correlationId\":\"tracking-test\",\"httpMethod\":\"GET\","
            + "\"requestUri\":\"/orders\",\"queryString\":null,\"responseStatus\":404,\"durationMs\":25,"
            + "\"remoteAddr\":\"127.0.0.1\",\"userAgent\":\"fixture\",\"errorMessage\":null,"
            + "\"requestTimestamp\":\"2030-01-02T12:34:56\"}";

    for (String path : new String[]{"/logs", "/logs/errors", "/logs/search?uri=/orders"}) {
      mvc.perform(get("/api/tracking" + path))
              .andExpect(status().isOk())
              .andExpect(content().string("[" + entry + "]"));
    }
    mvc.perform(get("/api/tracking/logs/tracking-test"))
            .andExpect(status().isOk())
            .andExpect(content().string(entry));
    mvc.perform(get("/api/tracking/logs/missing"))
            .andExpect(status().isNotFound())
            .andExpect(content().string(""));
  }
}
