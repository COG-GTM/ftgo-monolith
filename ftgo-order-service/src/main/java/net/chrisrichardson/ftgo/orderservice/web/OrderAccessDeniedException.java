package net.chrisrichardson.ftgo.orderservice.web;

public class OrderAccessDeniedException extends RuntimeException {
  public OrderAccessDeniedException() {
    super("Not permitted to perform this operation");
  }
}
