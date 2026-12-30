package net.chrisrichardson.ftgo.restaurantservice.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import net.chrisrichardson.ftgo.common.Money;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.apache.commons.lang3.builder.ToStringBuilder;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Embeddable
@Access(AccessType.FIELD)
public class MenuItem {

  @NotBlank
  private String id;
  @NotBlank
  private String name;
  @NotNull // the other services stop reading events at an item without a price
  private Money price;

  private MenuItem() {
  }

  public MenuItem(String id, String name, Money price) {
    this.id = id;
    this.name = name;
    this.price = price;
  }

  @Override
  public boolean equals(Object o) {
    return EqualsBuilder.reflectionEquals(this, o);
  }

  @Override
  public int hashCode() {
    return HashCodeBuilder.reflectionHashCode(this);
  }

  @Override
  public String toString() {
    return ToStringBuilder.reflectionToString(this);
  }

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public Money getPrice() {
    return price;
  }

  public void setPrice(Money price) {
    this.price = price;
  }

  @JsonIgnore
  @AssertTrue(message = "price must not be negative")
  public boolean isPriceNotNegative() {
    return price == null || price.isGreaterThanOrEqual(Money.ZERO);
  }
}
