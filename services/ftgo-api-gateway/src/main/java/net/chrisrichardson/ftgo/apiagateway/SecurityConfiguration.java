package net.chrisrichardson.ftgo.apiagateway;

import net.chrisrichardson.ftgo.apiagateway.web.WebConfiguration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.server.DefaultServerRedirectStrategy;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint;
import org.springframework.security.web.server.authentication.RedirectServerAuthenticationFailureHandler;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;
import org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher.MatchResult;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.function.Predicate;

/**
 * Two doors: a program sends a token with every request, a browser logs in and gets a session cookie.
 * The browser never sees a token.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfiguration {

  private static final List<HttpMethod> READ_ONLY = List.of(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS);

  @Bean
  @Order(1)
  public SecurityWebFilterChain programs(ServerHttpSecurity http) {
    return http
            .securityMatcher(matches(SecurityConfiguration::hasToken))
            // CSRF attacks need a cookie that the browser sends by itself, a bearer token is not one
            .csrf(ServerHttpSecurity.CsrfSpec::disable)
            .authorizeExchange(exchanges -> exchanges
                    .pathMatchers("/actuator/health/**").permitAll()
                    .anyExchange().authenticated())
            .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
            .build();
  }

  @Bean
  @Order(2)
  public SecurityWebFilterChain browsers(ServerHttpSecurity http,
                                         @Value("${ftgo.login.browser-url}") String loginUrl) {
    return http
            .csrf(csrf -> csrf
                    // the page reads the cookie XSRF-TOKEN and sends it back as the header X-XSRF-TOKEN,
                    // a page of somebody else cannot read it
                    .csrfTokenRepository(CookieServerCsrfTokenRepository.withHttpOnlyFalse())
                    .csrfTokenRequestHandler(new ServerCsrfTokenRequestAttributeHandler())
                    // without a cookie there is nothing to protect, the answer is 401
                    .requireCsrfProtectionMatcher(matches(request ->
                            !READ_ONLY.contains(request.getMethod()) && !request.getCookies().isEmpty())))
            .authorizeExchange(exchanges -> exchanges
                    .pathMatchers("/actuator/health/**").permitAll()
                    .pathMatchers(HttpMethod.GET, WebConfiguration.FILES).permitAll()
                    .anyExchange().authenticated())
            // JavaScript cannot follow a redirect to a login page, so the page decides what to do with a 401
            .exceptionHandling(errors -> errors
                    .authenticationEntryPoint(new HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED)))
            .oauth2Login(login -> login
                    .authenticationFailureHandler(new RedirectServerAuthenticationFailureHandler("/?login=failed")))
            .logout(logout -> logout.logoutSuccessHandler(alsoLogOutAt(loginUrl)))
            .build();
  }

  /** Without this the login page still knows the user, and the next login asks for no password. */
  private static ServerLogoutSuccessHandler alsoLogOutAt(String loginUrl) {
    return (webFilterExchange, authentication) -> {
      URI home = webFilterExchange.getExchange().getRequest().getURI().resolve("/");
      if (!(authentication.getPrincipal() instanceof OidcUser user)) {
        return new DefaultServerRedirectStrategy().sendRedirect(webFilterExchange.getExchange(), home);
      }
      URI logout = UriComponentsBuilder.fromUriString(loginUrl + "/protocol/openid-connect/logout")
              .queryParam("id_token_hint", "{token}")
              .queryParam("post_logout_redirect_uri", "{home}")
              .encode()
              .buildAndExpand(user.getIdToken().getTokenValue(), home)
              .toUri();
      return new DefaultServerRedirectStrategy().sendRedirect(webFilterExchange.getExchange(), logout);
    };
  }

  private static boolean hasToken(ServerHttpRequest request) {
    String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    return header != null && header.regionMatches(true, 0, "Bearer ", 0, 7);
  }

  private static ServerWebExchangeMatcher matches(Predicate<ServerHttpRequest> predicate) {
    return exchange -> predicate.test(exchange.getRequest()) ? MatchResult.match() : MatchResult.notMatch();
  }

}
