package net.chrisrichardson.ftgo.apiagateway;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** The first question of the page: who is logged in? 401 means nobody. */
@RestController
public class MeController {

  public record Me(String name, Collection<?> roles) {
  }

  private final ReactiveOAuth2AuthorizedClientManager clients;
  private final ReactiveJwtDecoder jwtDecoder;

  public MeController(ReactiveOAuth2AuthorizedClientManager clients, ReactiveJwtDecoder jwtDecoder) {
    this.clients = clients;
    this.jwtDecoder = jwtDecoder;
  }

  @GetMapping("/me")
  public Mono<Me> me(Authentication authentication, ServerWebExchange exchange) {
    // the cookie XSRF-TOKEN is written only when somebody asks for the value
    Mono<CsrfToken> csrfToken = exchange.getAttributeOrDefault(CsrfToken.class.getName(), Mono.empty());
    return csrfToken.then(accessToken(authentication)).map(MeController::toMe);
  }

  private Mono<Jwt> accessToken(Authentication authentication) {
    if (authentication instanceof JwtAuthenticationToken token) {
      return Mono.just(token.getToken());
    }
    // the roles are only in the access token, and that one is in the session
    return clients.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("ftgo").principal(authentication).build())
            .flatMap(client -> jwtDecoder.decode(client.getAccessToken().getTokenValue()));
  }

  private static Me toMe(Jwt token) {
    Map<String, Object> access = token.getClaimAsMap("realm_access");
    Object roles = access == null ? null : access.get("roles");
    return new Me(token.getClaimAsString("preferred_username"), roles instanceof Collection<?> c ? c : List.of());
  }

}
