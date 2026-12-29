package net.chrisrichardson.ftgo.consumerservice.domain;

import io.eventuate.tram.events.publisher.ResultWithEvents;
import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.common.PersonName;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "consumers")
@Access(AccessType.FIELD)
public class Consumer {

  @Id
  @GeneratedValue
  private Long id;

  @Embedded
  private PersonName name;

  // "sub" in the token of the user who created this consumer
  private String userId;

  private Consumer() {
  }

  public Consumer(PersonName name, String userId) {
    this.name = name;
    this.userId = userId;
  }


  public void validateOrderByConsumer(Money orderTotal) {
    // implement some business logic
  }

  public Long getId() {
    return id;
  }

  public PersonName getName() {
    return name;
  }

  public String getUserId() {
    return userId;
  }

  public static ResultWithEvents<Consumer> create(PersonName name, String userId) {
    return new ResultWithEvents<>(new Consumer(name, userId), new ConsumerCreated(userId));
  }
}
