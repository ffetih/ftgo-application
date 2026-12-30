package net.chrisrichardson.ftgo.endtoendtests;

import io.eventuate.util.test.async.Eventually;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The browser gets a session cookie from the gateway, never a token. */
public class BrowserLoginTests {

  private static final String GATEWAY = "http://localhost:8087";
  private static final String NEW_CONSUMER = "{\"name\":{\"firstName\":\"Alice\",\"lastName\":\"Doe\"}}";

  private final Browser browser = new Browser();

  @AfterEach
  public void closeBrowser() {
    browser.close();
  }

  private JsonPath logIn(String user) {
    assertEquals(401, browser.get(GATEWAY + "/me").statusCode());

    HttpResponse<String> page = browser.logIn(GATEWAY + "/oauth2/authorization/ftgo", user);
    assertEquals(200, page.statusCode());
    assertEquals(GATEWAY + "/", page.uri().toString());

    HttpResponse<String> me = browser.get(GATEWAY + "/me");
    assertEquals(200, me.statusCode());
    assertFalse(me.body().contains("eyJ"), "a token in the browser");
    return JsonPath.from(me.body());
  }

  @Test
  public void shouldShowThePageWithoutALogin() {
    HttpResponse<String> page = browser.get(GATEWAY + "/");
    assertEquals(200, page.statusCode());

    Matcher script = Pattern.compile("src=\"(/assets/[^\"]+)\"").matcher(page.body());
    assertTrue(script.find(), page.body());
    assertEquals(200, browser.get(GATEWAY + script.group(1)).statusCode());
  }

  @Test
  public void shouldTellTheBrowserWhoIsLoggedIn() {
    JsonPath rita = logIn("rita");

    assertEquals("rita", rita.getString("name"));
    assertEquals(List.of("restaurant"), rita.getList("roles"));
  }

  @Test
  public void shouldSendTheTokenOfTheSessionToTheServices() {
    logIn("alice");

    HttpResponse<String> consumer = browser.postJson(GATEWAY + "/consumers", NEW_CONSUMER);
    assertEquals(200, consumer.statusCode());
    int consumerId = JsonPath.from(consumer.body()).getInt("consumerId");

    // through a route, 403 until the order history has received the event about the new consumer
    Eventually.eventually("order history", () ->
            assertEquals(200, browser.get(GATEWAY + "/orders?consumerId=" + consumerId).statusCode()));

    // through the WebClient of the gateway
    assertEquals(404, browser.get(GATEWAY + "/orders/999999999").statusCode());
  }

  @Test
  public void shouldRejectPostWithoutCsrfToken() {
    logIn("alice");

    browser.forgetCookie(GATEWAY, "XSRF-TOKEN");
    assertEquals(403, browser.postJson(GATEWAY + "/consumers", NEW_CONSUMER).statusCode());
  }

  @Test
  public void shouldLogOutHereAndAtKeycloak() {
    logIn("alice");

    HttpResponse<String> page = browser.postForm(GATEWAY + "/logout",
            Map.of("_csrf", browser.cookie(GATEWAY, "XSRF-TOKEN")));
    assertEquals(GATEWAY + "/", page.uri().toString());
    assertEquals(401, browser.get(GATEWAY + "/me").statusCode());

    // the login page asks for the password again
    assertNotEquals(GATEWAY + "/", browser.get(GATEWAY + "/oauth2/authorization/ftgo").uri().toString());
  }

}
