package net.chrisrichardson.ftgo.orderservice.domain;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Copy of the data of the consumer service that this service needs, updated by events. */
@Entity
@Table(name = "order_service_consumers")
@Access(AccessType.FIELD)
public class Consumer {

  @Id
  private Long id;

  private String userId;

  private Consumer() {
  }

  public Consumer(long id, String userId) {
    this.id = id;
    this.userId = userId;
  }

  public Long getId() {
    return id;
  }

  public String getUserId() {
    return userId;
  }
}
