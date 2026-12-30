package net.chrisrichardson.ftgo.apiagateway.web;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "web.destinations")
public record WebDestinations(@NotNull String webUrl) {
}
