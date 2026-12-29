package net.chrisrichardson.ftgo.consumerservice.domain;

import io.eventuate.tram.events.common.DomainEvent;

// The name of the class is part of the message, so it stays in this package
public class ConsumerCreated implements DomainEvent {

  private String userId;

  public ConsumerCreated() {
  }

  public ConsumerCreated(String userId) {
    this.userId = userId;
  }

  /** "sub" in the token of the user who created the consumer */
  public String getUserId() {
    return userId;
  }

  public void setUserId(String userId) {
    this.userId = userId;
  }
}
