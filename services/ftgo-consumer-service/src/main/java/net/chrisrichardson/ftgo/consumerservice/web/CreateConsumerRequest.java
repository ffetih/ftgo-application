package net.chrisrichardson.ftgo.consumerservice.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import net.chrisrichardson.ftgo.common.PersonName;

public class CreateConsumerRequest {
  @NotNull
  @Valid
  private PersonName name;

  public PersonName getName() {
    return name;
  }

  public void setName(PersonName name) {
    this.name = name;
  }

  public CreateConsumerRequest(PersonName name) {

    this.name = name;
  }

  private CreateConsumerRequest() {
  }


}
