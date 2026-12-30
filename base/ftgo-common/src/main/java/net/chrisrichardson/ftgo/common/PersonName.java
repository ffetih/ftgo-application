package net.chrisrichardson.ftgo.common;

import jakarta.validation.constraints.NotBlank;

public class PersonName {
  @NotBlank
  private String firstName;
  @NotBlank
  private String lastName;

  private PersonName() {
  }

  public PersonName(String firstName, String lastName) {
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