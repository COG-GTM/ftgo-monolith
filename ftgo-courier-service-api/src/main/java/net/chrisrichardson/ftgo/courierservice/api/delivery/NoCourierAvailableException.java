package net.chrisrichardson.ftgo.courierservice.api.delivery;

public class NoCourierAvailableException extends RuntimeException {
  public NoCourierAvailableException() {
    super("No courier available for assignment");
  }
}
