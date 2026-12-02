package net.chrisrichardson.ftgo.consumerservice.api.web;

import net.chrisrichardson.ftgo.common.api.web.PersonNameResponse;

public class GetConsumerResponse extends CreateConsumerResponse {
  private PersonNameResponse name;

  private GetConsumerResponse() {
  }

  public PersonNameResponse getName() {
    return name;
  }

  public GetConsumerResponse(PersonNameResponse name) {

    this.name = name;
  }
}
