package net.chrisrichardson.ftgo.endtoendtests;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Just enough of a browser to log in: cookies, redirects and one form. */
class Browser implements AutoCloseable {

  private final HttpClient client = HttpClient.newHttpClient(); // does not follow redirects
  // Not the CookieManager of Java: Keycloak marks its cookies as "Secure", and Java then wants HTTPS.
  // Real browsers accept them for localhost.
  private final Map<String, Map<String, String>> cookies = new TreeMap<>();

  HttpResponse<String> get(String url) {
    return send(HttpRequest.newBuilder(URI.create(url)));
  }

  HttpResponse<String> postJson(String url, String json) {
    HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json));
    String csrfToken = cookie(url, "XSRF-TOKEN");
    if (csrfToken != null) {
      request.header("X-XSRF-TOKEN", csrfToken);
    }
    return send(request);
  }

  HttpResponse<String> postForm(String url, Map<String, String> fields) {
    String body = fields.entrySet().stream()
            .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
            .collect(Collectors.joining("&"));
    return send(HttpRequest.newBuilder(URI.create(url))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body)));
  }

  /** Fills in the login page. The password of the test users is the user name. */
  HttpResponse<String> logIn(String loginUrl, String user) {
    HttpResponse<String> page = get(loginUrl);
    Matcher form = Pattern.compile("<form[^>]*action=\"([^\"]+)\"").matcher(page.body());
    if (!form.find()) {
      throw new IllegalStateException("no login form: " + page.statusCode() + " " + page.uri());
    }
    return postForm(form.group(1).replace("&amp;", "&"), Map.of("username", user, "password", user));
  }

  String cookie(String url, String name) {
    return cookiesOf(URI.create(url)).get(name);
  }

  void forgetCookie(String url, String name) {
    cookiesOf(URI.create(url)).remove(name);
  }

  private Map<String, String> cookiesOf(URI uri) {
    return cookies.computeIfAbsent(uri.getAuthority(), a -> new TreeMap<>());
  }

  private HttpResponse<String> send(HttpRequest.Builder builder) {
    for (int redirects = 0; redirects < 10; redirects++) {
      URI uri = builder.build().uri();
      if (!cookiesOf(uri).isEmpty()) {
        builder.header("Cookie", cookiesOf(uri).entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("; ")));
      }
      HttpResponse<String> response = exchange(builder.build());
      response.headers().allValues("Set-Cookie").forEach(header -> remember(uri, header));
      if (response.statusCode() / 100 != 3) {
        return response;
      }
      builder = HttpRequest.newBuilder(uri.resolve(response.headers().firstValue("Location").orElseThrow()));
    }
    throw new IllegalStateException("too many redirects");
  }

  private void remember(URI uri, String header) {
    String[] pair = header.split(";", 2)[0].split("=", 2);
    if (pair[1].isEmpty() || header.toLowerCase().contains("max-age=0")) {
      cookiesOf(uri).remove(pair[0]);
    } else {
      cookiesOf(uri).put(pair[0], pair[1]);
    }
  }

  private HttpResponse<String> exchange(HttpRequest request) {
    try {
      return client.send(request, HttpResponse.BodyHandlers.ofString());
    } catch (IOException e) {
      throw new IllegalStateException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  @Override
  public void close() {
    client.close();
  }

}
