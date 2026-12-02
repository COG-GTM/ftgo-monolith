package net.chrisrichardson.ftgo.common.api.web;

import java.time.LocalDateTime;

public class DeliveryActionResponse {
  private String type;
  private LocalDateTime time;

  private DeliveryActionResponse() {
  }

  public DeliveryActionResponse(String type, LocalDateTime time) {
    this.type = type;
    this.time = time;
  }

  public String getType() {
    return type;
  }

  public LocalDateTime getTime() {
    return time;
  }
}
