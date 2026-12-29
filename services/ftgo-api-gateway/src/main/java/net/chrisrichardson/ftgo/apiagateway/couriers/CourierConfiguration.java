package net.chrisrichardson.ftgo.apiagateway.couriers;

import net.chrisrichardson.ftgo.apiagateway.BrowserSession;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(CourierDestinations.class)
public class CourierConfiguration {

  @Bean
  public RouteLocator courierProxyRouting(RouteLocatorBuilder builder, CourierDestinations destinations) {
    return builder.routes()
            .route(r -> r.path("/couriers/me").and().method("GET").filters(BrowserSession::replaceWithToken).uri(destinations.deliveryServiceUrl()))
            .route(r -> r.path("/couriers/me/availability").and().method("POST").filters(BrowserSession::replaceWithToken).uri(destinations.deliveryServiceUrl()))
            .build();
  }

}
