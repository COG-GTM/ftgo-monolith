package net.chrisrichardson.ftgo.common.api.web;

import io.swagger.annotations.ApiModel;

import java.time.LocalDateTime;

@ApiModel("Action")
public class DeliveryActionResponse {
  public enum Type {
    PICKUP, DROPOFF
  }

  private Type type;
  private LocalDateTime time;

  private DeliveryActionResponse() {
  }

  public DeliveryActionResponse(Type type, LocalDateTime time) {
    this.type = type;
    this.time = time;
  }

  public Type getType() {
    return type;
  }

  public LocalDateTime getTime() {
    return time;
  }
}
