package net.chrisrichardson.ftgo.apiagateway.restaurants;

import net.chrisrichardson.ftgo.apiagateway.BrowserSession;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RestaurantDestinations.class)
public class RestaurantConfiguration {

  @Bean
  public RouteLocator restaurantProxyRouting(RouteLocatorBuilder builder, RestaurantDestinations destinations) {
    return builder.routes()
            .route(r -> r.path("/restaurants").and().method("GET", "POST").filters(BrowserSession::replaceWithToken).uri(destinations.restaurantServiceUrl()))
            .route(r -> r.path("/restaurants/*").and().method("GET").filters(BrowserSession::replaceWithToken).uri(destinations.restaurantServiceUrl()))
            .route(r -> r.path("/tickets").and().method("GET").filters(BrowserSession::replaceWithToken).uri(destinations.kitchenServiceUrl()))
            .route(r -> r.path("/tickets/*/accept").and().method("POST").filters(BrowserSession::replaceWithToken).uri(destinations.kitchenServiceUrl()))
            .build();
  }

}
