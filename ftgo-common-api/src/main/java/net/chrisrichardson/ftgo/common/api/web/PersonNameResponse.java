package net.chrisrichardson.ftgo.common.api.web;

public class PersonNameResponse {
  private String firstName;
  private String lastName;

  private PersonNameResponse() {
  }

  public PersonNameResponse(String firstName, String lastName) {
    this.firstName = firstName;
    this.lastName = lastName;
  }

  public String getFirstName() {
    return firstName;
  }

  public String getLastName() {
    return lastName;
  }
}
