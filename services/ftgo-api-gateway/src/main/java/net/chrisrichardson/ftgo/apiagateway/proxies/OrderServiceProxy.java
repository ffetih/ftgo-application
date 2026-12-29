package net.chrisrichardson.ftgo.apiagateway.proxies;

import net.chrisrichardson.ftgo.apiagateway.orders.OrderDestinations;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Service
public class OrderServiceProxy {


  private OrderDestinations orderDestinations;

  private WebClient client;

  public OrderServiceProxy(OrderDestinations orderDestinations, WebClient client) {
    this.orderDestinations = orderDestinations;
    this.client = client;
  }

  public Mono<OrderInfo> findOrderById(String orderId) {
    return client
            .get()
            .uri(orderDestinations.getOrderServiceUrl() + "/orders/{orderId}", orderId)
            .exchangeToMono(resp -> {
              HttpStatusCode status = resp.statusCode();
              if (status.isSameCodeAs(HttpStatus.OK))
                return resp.bodyToMono(OrderInfo.class);
              if (status.isSameCodeAs(HttpStatus.NOT_FOUND))
                return Mono.error(new OrderNotFoundException());
              if (status.isSameCodeAs(HttpStatus.FORBIDDEN))
                return Mono.error(new AccessDeniedException("not the owner of order " + orderId));
              return Mono.error(new RuntimeException("Unknown" + status));
            });
  }


}
