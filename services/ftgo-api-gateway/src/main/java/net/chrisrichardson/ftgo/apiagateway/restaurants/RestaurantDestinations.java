package net.chrisrichardson.ftgo.apiagateway.restaurants;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "restaurant.destinations")
public record RestaurantDestinations(@NotNull String restaurantServiceUrl, @NotNull String kitchenServiceUrl) {
}
