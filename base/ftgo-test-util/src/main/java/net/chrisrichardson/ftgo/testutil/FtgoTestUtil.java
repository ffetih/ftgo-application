package net.chrisrichardson.ftgo.testutil;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class FtgoTestUtil {

  public static <T> void assertPresent(Optional<T> value) {
    assertTrue(value.isPresent());
  }

  public static String getDockerHostIp() {
    return Optional.ofNullable(System.getenv("DOCKER_HOST_IP")).orElse("localhost");
  }

  /** "sub" in the token, the id of the user */
  public static String getUserId(String token) {
    String claims = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
    Matcher matcher = Pattern.compile("\"sub\":\"([^\"]+)\"").matcher(claims);
    assertTrue(matcher.find(), "no sub in the token");
    return matcher.group(1);
  }

  /** Gets an access token for a user of the test realm. The password is the user name. */
  public static String getToken(String user) {
    HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:8190/realms/ftgo/protocol/openid-connect/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(
                    "grant_type=password&client_id=ftgo-tests&username=" + user + "&password=" + user))
            .build();
    try (HttpClient client = HttpClient.newHttpClient()) {
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      Matcher matcher = Pattern.compile("\"access_token\":\"([^\"]+)\"").matcher(response.body());
      assertTrue(matcher.find(), () -> "no token for " + user + ": " + response.statusCode() + " " + response.body());
      return matcher.group(1);
    } catch (IOException e) {
      throw new IllegalStateException("Is Keycloak running?", e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
