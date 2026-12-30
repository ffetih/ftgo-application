package net.chrisrichardson.ftgo.apiagateway.web;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The pages have the same address as the API: the session cookie works, and no CORS is needed. */
@Configuration
@EnableConfigurationProperties(WebDestinations.class)
public class WebConfiguration {

  /** Files that everybody may read, also without a login. */
  public static final String[] FILES = {"/", "/index.html", "/favicon.svg", "/assets/**"};

  @Bean
  public RouteLocator webProxyRouting(RouteLocatorBuilder builder, WebDestinations destinations) {
    return builder.routes()
            .route(r -> r.path(FILES).and().method("GET").filters(f -> f.removeRequestHeader("Cookie")).uri(destinations.webUrl()))
            .build();
  }

}
