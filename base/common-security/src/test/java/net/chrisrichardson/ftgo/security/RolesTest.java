package net.chrisrichardson.ftgo.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** From the token to the answer: the claim is read, and @PreAuthorize is really checked. */
@SpringBootTest(classes = RolesTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class RolesTest {

  @Configuration
  @EnableAutoConfiguration
  @Import(KitchenDoor.class)
  public static class Config {

    // Plays the role of Keycloak: the text of the token is the name of the role
    @Bean
    public JwtDecoder jwtDecoder() {
      return token -> {
        Jwt.Builder jwt = Jwt.withTokenValue(token).header("alg", "none").subject("somebody");
        if (!token.equals("no-roles")) {
          jwt.claim("realm_access", Map.of("roles", List.of(token)));
        }
        return jwt.build();
      };
    }
  }

  @RestController
  public static class KitchenDoor {

    @GetMapping("/kitchen")
    @PreAuthorize("hasRole('restaurant')")
    public String open() {
      return "open";
    }
  }

  @LocalServerPort
  private int port;

  @Test
  public void shouldAcceptTheRightRole() throws Exception {
    assertEquals(200, getStatus("restaurant"));
  }

  @Test
  public void shouldRejectAnotherRole() throws Exception {
    assertEquals(403, getStatus("courier"));
  }

  @Test
  public void shouldRejectATokenWithoutRoles() throws Exception {
    assertEquals(403, getStatus("no-roles"));
  }

  private int getStatus(String token) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/kitchen"))
            .header("Authorization", "Bearer " + token)
            .build();
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
  }

}
