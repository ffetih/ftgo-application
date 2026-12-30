package net.chrisrichardson.ftgo.apiagateway;


import tools.jackson.databind.json.JsonMapper;
import net.chrisrichardson.ftgo.apiagateway.orders.OrderDetails;
import net.chrisrichardson.ftgo.apiagateway.proxies.OrderInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.wiremock.spring.EnableWireMock;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(classes = ApiGatewayIntegrationTestConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties={"order.destinations.orderServiceUrl=http://localhost:${wiremock.server.port}",
                "order.destinations.orderHistoryServiceUrl=http://localhost:8083",
                "restaurant.destinations.restaurantServiceUrl=http://localhost:9999",
                "restaurant.destinations.kitchenServiceUrl=http://localhost:9999",
                "courier.destinations.deliveryServiceUrl=http://localhost:9999",
                "web.destinations.webUrl=http://localhost:9999",
                "consumer.destinations.consumerServiceUrl=http://localhost:9999"
                  })
@EnableWireMock // a random port, in ${wiremock.server.port}
public class ApiGatewayIntegrationTest {

    @LocalServerPort
    private int port;

    private WebClient webClient(String path, String token) {
        return WebClient.builder()
                .baseUrl("http://localhost:" + port + path)
                .defaultHeaders(headers -> headers.setBearerAuth(token))
                .build();
    }

    @Test
    public void shouldRejectRequestWithoutValidToken() {

        for (WebClient client : new WebClient[]{
                WebClient.create("http://localhost:" + port + "/orders/1"),
                webClient("/orders/1", "forged-token")}) {

            HttpStatusCode get = client.get().exchangeToMono(r -> r.releaseBody().thenReturn(r.statusCode())).block();
            assertEquals(HttpStatus.UNAUTHORIZED, get);

            HttpStatusCode post = client.post().exchangeToMono(r -> r.releaseBody().thenReturn(r.statusCode())).block();
            assertEquals(HttpStatus.UNAUTHORIZED, post);
        }

        // the order service never saw these requests
        verify(0, anyRequestedFor(anyUrl()));

    }

    @Test
    public void shouldRejectPostThatOnlyHasACookie() {

        // what a page of somebody else can do: the browser adds the cookie, but the page cannot read it
        HttpStatusCode status = WebClient.create("http://localhost:" + port + "/orders")
                .post().cookie("SESSION", "stolen").exchangeToMono(r -> r.releaseBody().thenReturn(r.statusCode())).block();

        assertEquals(HttpStatus.FORBIDDEN, status);
        verify(0, anyRequestedFor(anyUrl()));

    }

    @Test
    public void shouldForbidOrderOfAnotherConsumer() {

        stubFor(get(urlEqualTo("/orders/1")).willReturn(aResponse().withStatus(403)));

        HttpStatusCode status = webClient("/orders/1", ApiGatewayIntegrationTestConfiguration.VALID_TOKEN)
                .get().exchangeToMono(r -> r.releaseBody().thenReturn(r.statusCode())).block();

        assertEquals(HttpStatus.FORBIDDEN, status);

    }

    @Test
    public void shouldProxyCreateOrder() {

        String expectedResponse = "{}";

        stubFor(post(urlEqualTo("/orders"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(expectedResponse)));


        WebClient client = webClient("/orders", ApiGatewayIntegrationTestConfiguration.VALID_TOKEN);

        ResponseEntity<String> z = client
                .post()
                .body(BodyInserters.fromValue("{}"))
                .exchangeToMono(r -> r.toEntity(String.class))
                .block();

        assertNotNull(z);
        assertEquals(HttpStatus.OK, z.getStatusCode());
        assertEquals(expectedResponse, z.getBody());

        verify(postRequestedFor(urlMatching("/orders")));

    }

    @Test
    public void shouldProxyGetOrderDetails() {

        String orderId = "1";

        OrderDetails expectedOrderDetails = new OrderDetails(new OrderInfo(orderId, "CREATED"));
        JsonMapper objectMapper = new JsonMapper();

        String body = objectMapper.writeValueAsString(expectedOrderDetails.getOrderInfo());

        String expectedPath = "/orders/" + orderId;

        stubFor(get(urlEqualTo(expectedPath))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", MediaType.APPLICATION_JSON.toString())
                        .withBody(body)));


        WebClient client = webClient("/orders/1", ApiGatewayIntegrationTestConfiguration.VALID_TOKEN);

        ResponseEntity<OrderDetails> z = client
                .get()
                .exchangeToMono(r -> r.toEntity(OrderDetails.class))
                .block();

        assertNotNull(z);
        assertEquals(HttpStatus.OK, z.getStatusCode());
        assertEquals(expectedOrderDetails, z.getBody(), body);

        verify(getRequestedFor(urlMatching(expectedPath))
                .withHeader("Authorization", equalTo("Bearer " + ApiGatewayIntegrationTestConfiguration.VALID_TOKEN)));

    }

}
