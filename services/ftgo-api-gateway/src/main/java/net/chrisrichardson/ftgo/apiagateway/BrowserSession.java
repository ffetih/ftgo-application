package net.chrisrichardson.ftgo.apiagateway;

import org.springframework.cloud.gateway.route.builder.GatewayFilterSpec;

public class BrowserSession {

  /**
   * A browser sends a session cookie, the services want a token.
   * A request that already has a token goes through as it is.
   */
  public static GatewayFilterSpec replaceWithToken(GatewayFilterSpec filters) {
    return filters.tokenRelay().removeRequestHeader("Cookie");
  }

}
