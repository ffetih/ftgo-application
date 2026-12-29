package net.chrisrichardson.ftgo.apiagateway.couriers;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "courier.destinations")
public record CourierDestinations(@NotNull String deliveryServiceUrl) {
}
