package net.chrisrichardson.ftgo.apiagateway;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.reactor.netty.NettyReactiveWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

@Configuration
@EnableAutoConfiguration
@ComponentScan
public class ApiGatewayIntegrationTestConfiguration {

  static final String VALID_TOKEN = "valid-token";

  // Plays the role of Keycloak
  @Bean
  public ReactiveJwtDecoder jwtDecoder() {
    return token -> VALID_TOKEN.equals(token)
            ? Mono.just(Jwt.withTokenValue(token).header("alg", "none").subject("alice").build())
            : Mono.error(new BadJwtException("unknown token"));
  }

  // Force it to be Netty to avoid casting exception in NettyWriteResponseFilter
  // Wiremock adds dependency on Jetty

  @Bean
  public NettyReactiveWebServerFactory NettyReactiveWebServerFactory() {
    return new NettyReactiveWebServerFactory();
  }


}
