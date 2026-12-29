package net.chrisrichardson.ftgo.endtoendtests;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.ObjectMapperConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.path.json.JsonPath;
import io.eventuate.common.json.mapper.JSonMapper;
import io.eventuate.util.test.async.UrlTesting;
import net.chrisrichardson.ftgo.apis.model.consumerservice.CreateConsumerRequest;
import net.chrisrichardson.ftgo.apis.model.consumerservice.PersonName;
import net.chrisrichardson.ftgo.apis.model.restaurantservice.CreateRestaurantRequest;
import net.chrisrichardson.ftgo.apis.model.restaurantservice.MenuItem;
import net.chrisrichardson.ftgo.apis.model.restaurantservice.RestaurantMenu;
import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.common.CommonJsonMapperInitializer;
import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.common.RevisedOrderLineItem;
import net.chrisrichardson.ftgo.deliveryservice.api.web.CourierAvailability;
import net.chrisrichardson.ftgo.kitchenservice.api.web.TicketAcceptance;
import net.chrisrichardson.ftgo.orderservice.api.events.OrderState;
import net.chrisrichardson.ftgo.orderservice.api.web.CreateOrderRequest;
import net.chrisrichardson.ftgo.orderservice.api.web.ReviseOrderRequest;
import io.eventuate.util.test.async.Eventually;
import net.chrisrichardson.ftgo.testutil.FtgoTestUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EndToEndTests {

  // TODO Move to a shared module

  public static final String CHICKED_VINDALOO_MENU_ITEM_ID = "1";
  public static final String RESTAURANT_NAME = "My Restaurant";

  private final int revisedQuantityOfChickenVindaloo = 10;
  private String host = FtgoTestUtil.getDockerHostIp();

  private int consumerId;
  private int restaurantId;
  private int orderId;
  private final Money priceOfChickenVindaloo = new Money("12.34");

  private String baseUrl(int port, String path, String... pathElements) {
    assertNotNull(host, "host");

    StringBuilder sb = new StringBuilder("http://");
    sb.append(host);
    sb.append(":");
    sb.append(port);
    sb.append("/");
    sb.append(path);

    for (String pe : pathElements) {
      sb.append("/");
      sb.append(pe);
    }
    String s = sb.toString();
    System.out.println("url=" + s);
    return s;
  }

  private int consumerPort = 8081;
  private int orderPort = 8082;
  private int accountingPort = 8085;
  private int restaurantsPort = 8084;
  private int kitchenPort = 8083;
  private int apiGatewayPort = 8087;
  private int deliveryServicePort = 8089;


  private String consumerBaseUrl(String... pathElements) {
    return baseUrl(consumerPort, "consumers", pathElements);
  }

  private String accountingBaseUrl(String... pathElements) {
    return baseUrl(accountingPort, "accounts", pathElements);
  }

  private String restaurantBaseUrl(String... pathElements) {
    return baseUrl(restaurantsPort, "restaurants", pathElements);
  }

  private String kitchenRestaurantBaseUrl(String... pathElements) {
    return kitchenServiceBaseUrl("restaurants", pathElements);
  }

  private String kitchenServiceBaseUrl(String first, String... pathElements) {
    return baseUrl(kitchenPort, first, pathElements);
  }

  private String orderBaseUrl(String... pathElements) {
    return baseUrl(apiGatewayPort, "orders", pathElements);
  }

  private String deliveryServiceBaseUrl(String first, String... pathElements) {
    return baseUrl(deliveryServicePort, first, pathElements);
  }

  private String orderRestaurantBaseUrl(String... pathElements) {
    return baseUrl(orderPort, "restaurants", pathElements);
  }

  private String orderHistoryBaseUrl(String... pathElements) {
    return baseUrl(apiGatewayPort, "orders", pathElements);
  }

  @BeforeAll
  public static void initialize() {
    CommonJsonMapperInitializer.registerMoneyModule();

    RestAssured.config = RestAssuredConfig.config().objectMapperConfig(new ObjectMapperConfig().jackson3ObjectMapperFactory(
            (aClass, s) -> JSonMapper.objectMapper
    ));

    // from here on every REST Assured request has the token of alice, see send() for the other users
    RestAssured.requestSpecification = new RequestSpecBuilder()
            .addHeader("Authorization", "Bearer " + FtgoTestUtil.getToken("alice"))
            .build();

  }

  @Test
  public void shouldRejectRequestWithoutToken() throws Exception {
    assertEquals(401, getStatusWithoutToken(orderHistoryBaseUrl() + "?consumerId=1"));
  }

  @Test
  public void shouldRejectRequestThatSkipsTheGateway() throws Exception {
    for (int port : new int[]{consumerPort, orderPort, kitchenPort, restaurantsPort, accountingPort, 8086, deliveryServicePort}) {
      assertEquals(401, getStatusWithoutToken(baseUrl(port, "orders", "1")), "port " + port);
    }
  }

  @Test
  public void shouldNotLetBobSeeOrChangeTheOrderOfAlice() throws Exception {
    createOrder(); // as alice

    String id = Integer.toString(orderId);
    HttpRequest.Builder[] requests = {
            get(orderHistoryBaseUrl() + "?consumerId=" + consumerId),
            get(orderBaseUrl(id)),
            post(orderBaseUrl(id, "cancel"), "{}"),
            post(orderBaseUrl(id, "revise"), JSonMapper.toJson(new ReviseOrderRequest(
                    Collections.singletonList(new RevisedOrderLineItem(1, CHICKED_VINDALOO_MENU_ITEM_ID))))),
            post(orderBaseUrl(), JSonMapper.toJson(newCreateOrderRequest(consumerId, restaurantId))),
            // without the gateway
            get(baseUrl(orderPort, "orders", id)),
            get(baseUrl(8086, "orders", id)),
            get(consumerBaseUrl(Integer.toString(consumerId)))};

    String bob = FtgoTestUtil.getToken("bob");
    for (HttpRequest.Builder request : requests) {
      assertEquals(403, getStatus(request.header("Authorization", "Bearer " + bob)), request.build().toString());
    }

    verifyOrderAuthorized(orderId); // nothing has changed
  }

  @Test
  public void shouldAskForTheRightRole() {
    String acceptTicket = kitchenServiceBaseUrl("tickets", "1", "accept");
    String createRestaurant = restaurantBaseUrl();
    String availability = deliveryServiceBaseUrl("couriers", "me", "availability");
    String delivery = deliveryServiceBaseUrl("deliveries", "1");

    for (String user : new String[]{"alice", "carl"}) { // not a restaurant
      assertEquals(403, send(user, post(acceptTicket, newTicketAcceptance())).statusCode(), user);
      assertEquals(403, send(user, post(createRestaurant, newCreateRestaurantRequest())).statusCode(), user);
    }
    for (String user : new String[]{"alice", "rita"}) { // not a courier
      assertEquals(403, send(user, post(availability, JSonMapper.toJson(new CourierAvailability(true)))).statusCode(), user);
      assertEquals(403, send(user, get(delivery)).statusCode(), user);
    }
  }

  @Test
  public void shouldLetOnlyTheOwnerOfTheRestaurantSeeAndAcceptATicket() {
    createOrder(); // in the restaurant of rita
    noteCourierAvailable();

    String tickets = baseUrl(apiGatewayPort, "tickets");
    String accept = tickets + "/" + orderId + "/accept"; // the ticket has the id of the order

    // ron has the same role, but another restaurant
    assertFalse(getList("ron", tickets, "id").contains(orderId));
    assertEquals(403, send("ron", post(accept, newTicketAcceptance())).statusCode());
    assertEquals("AWAITING_ACCEPTANCE", getStateOfTicket(tickets));

    assertEquals(200, send("rita", post(accept, newTicketAcceptance())).statusCode());
    assertEquals("ACCEPTED", getStateOfTicket(tickets));
  }

  private String getStateOfTicket(String tickets) {
    return JsonPath.from(send("rita", get(tickets)).body()).getString("find { it.id == " + orderId + " }.state");
  }

  @Test
  public void shouldListRestaurantsWithTheirMenus() {
    int id = createRestaurant(); // as rita
    String restaurants = baseUrl(apiGatewayPort, "restaurants");

    JsonPath all = JsonPath.from(send("alice", get(restaurants)).body());
    assertEquals(RESTAURANT_NAME, all.getString("find { it.id == " + id + " }.name"));
    assertEquals(priceOfChickenVindaloo.asString(), all.getString("find { it.id == " + id + " }.menu.menuItems[0].price"));

    assertTrue(getList("rita", restaurants + "?mine=true", "id").contains(id));
    assertFalse(getList("ron", restaurants + "?mine=true", "id").contains(id));
  }

  @Test
  public void shouldListOnlyMyConsumers() {
    int id = createConsumer(); // as alice
    String consumers = baseUrl(apiGatewayPort, "consumers");

    assertTrue(getList("alice", consumers, "consumerId").contains(id));
    assertFalse(getList("bob", consumers, "consumerId").contains(id));
  }

  private List<Integer> getList(String user, String url, String field) {
    HttpResponse<String> response = send(user, get(url));
    assertEquals(200, response.statusCode(), url);
    return JsonPath.from(response.body()).getList(field);
  }

  private HttpResponse<String> send(String user, HttpRequest.Builder request) {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request.header("Authorization", "Bearer " + FtgoTestUtil.getToken(user)).build(),
              HttpResponse.BodyHandlers.ofString());
    } catch (IOException e) {
      throw new IllegalStateException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private HttpRequest.Builder get(String url) {
    return HttpRequest.newBuilder(URI.create(url));
  }

  private HttpRequest.Builder post(String url, String json) {
    return get(url).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
  }

  private int getStatusWithoutToken(String url) throws Exception {
    return getStatus(get(url));
  }

  // not REST Assured, because that always sends the token of alice
  private int getStatus(HttpRequest.Builder request) throws Exception {
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
  }

  @Test
  public void shouldCreateReviseAndCancelOrder() {

    createOrder();

    reviseOrder();

    cancelOrder();

  }

  @Test
  public void shouldDeliverOrder() {

    createOrder();

    noteCourierAvailable();

    acceptTicket();

    assertOrderAssignedToCourier();

  }

  @Test
  public void shouldDeliverWhenACourierComesLater() throws InterruptedException {
    noteCourierAvailable(false); // carl is the only one

    createOrder();
    acceptTicket();
    TimeUnit.SECONDS.sleep(5); // the delivery service gets the event and finds nobody

    noteCourierAvailable();

    Eventually.eventually("delivery of carl", () -> {
      JsonPath me = JsonPath.from(send("carl", get(baseUrl(apiGatewayPort, "couriers", "me"))).body());
      assertTrue(me.getBoolean("available"));
      assertEquals("SCHEDULED", me.getString("deliveries.find { it.id == " + orderId + " }.state"));
    });
  }

  @Test
  public void testSwaggerUiUrls() throws IOException {
    testSwaggerUiUrl(8081);
    testSwaggerUiUrl(8082);
    testSwaggerUiUrl(8084);
    testSwaggerUiUrl(8086);
  }

  private void testSwaggerUiUrl(int port) throws IOException {
    UrlTesting.assertUrlStatusIsOk("localhost", port, "/swagger-ui/index.html");
  }

  private void reviseOrder() {
    reviseOrder(orderId);
    verifyOrderRevised(orderId);
  }

  private void verifyOrderRevised(int orderId) {
    Eventually.eventually(String.format("verifyOrderRevised state %s", orderId), () -> {
      String orderTotal = given().
              when().
              get(baseUrl(orderPort, "orders", Integer.toString(orderId))).
              then().
              statusCode(200)
              .extract().
                      path("orderTotal");
      assertEquals(priceOfChickenVindaloo.multiply(revisedQuantityOfChickenVindaloo).asString(), orderTotal);
    });
    Eventually.eventually(String.format("verifyOrderRevised state %s", orderId), () -> {
      String state = given().
              when().
              get(orderBaseUrl(Integer.toString(orderId))).
              then().
              statusCode(200)
              .extract().
                      path("orderInfo.state");
      assertEquals("APPROVED", state);
    });
  }

  private void reviseOrder(int orderId) {
    given().
            body(new ReviseOrderRequest(Collections.singletonList(new RevisedOrderLineItem(revisedQuantityOfChickenVindaloo, CHICKED_VINDALOO_MENU_ITEM_ID))))
            .contentType("application/json").
            when().
            post(orderBaseUrl(Integer.toString(orderId), "revise")).
            then().
            statusCode(200);
  }


  private void createOrder() {
    consumerId = createConsumer();

    verifyAccountCreatedForConsumer(consumerId);

    restaurantId = createRestaurant();

    verifyRestaurantCreatedInKitchenService(restaurantId);

    verifyRestaurantCreatedInOrderService(restaurantId);

    // 403 until the order service has received the event about the new consumer
    Eventually.eventually("createOrder", () -> orderId = createOrder(consumerId, restaurantId));

    verifyOrderAuthorized(orderId);

    verifyOrderHistoryUpdated(orderId, consumerId, OrderState.APPROVED.name());
  }

  private void cancelOrder() {
    cancelOrder(orderId);

    verifyOrderCancelled(orderId);

    verifyOrderHistoryUpdated(orderId, consumerId, OrderState.CANCELLED.name());

  }

  private void verifyOrderCancelled(int orderId) {
    Eventually.eventually(String.format("verifyOrderCancelled %s", orderId), () -> {
      String state = given().
              when().
              get(orderBaseUrl(Integer.toString(orderId))).
              then().
              statusCode(200)
              .extract().
                      path("orderInfo.state");
      assertEquals("CANCELLED", state);
    });

  }

  private void cancelOrder(int orderId) {
    given().
            body("{}").
            contentType("application/json").
            when().
            post(orderBaseUrl(Integer.toString(orderId), "cancel")).
            then().
            statusCode(200);

  }

  private Integer createConsumer() {
    Integer consumerId =
            given().
                    body(new CreateConsumerRequest().name(new PersonName().firstName("John").lastName("Doe"))).
                    contentType("application/json").
                    when().
                    post(consumerBaseUrl()).
                    then().
                    statusCode(200).
                    extract().
                    path("consumerId");

    assertNotNull(consumerId);
    return consumerId;
  }

  private void verifyAccountCreatedForConsumer(int consumerId) {
    Eventually.eventually(() ->
            given().
                    when().
                    get(accountingBaseUrl(Integer.toString(consumerId))).
                    then().
                    statusCode(200));

  }

  private String newCreateRestaurantRequest() {
    return JSonMapper.toJson(new CreateRestaurantRequest().name(RESTAURANT_NAME)
            .address(new net.chrisrichardson.ftgo.apis.model.restaurantservice.Address()
                    .street1("1 Main Street").street2("Unit 99").city("Oakland").state("CA").zip("94611"))
            .menu(
                    new RestaurantMenu().addMenuItemsItem(
                            new MenuItem().id(CHICKED_VINDALOO_MENU_ITEM_ID)
                                    .name("Chicken Vindaloo")
                                    .price(priceOfChickenVindaloo.asString()))));
  }

  private int createRestaurant() {
    HttpResponse<String> response = send("rita", post(restaurantBaseUrl(), newCreateRestaurantRequest()));
    assertEquals(200, response.statusCode());
    return JsonPath.from(response.body()).getInt("id");
  }

  private void verifyRestaurantCreatedInKitchenService(int restaurantId) {
    Eventually.eventually(String.format("verifyRestaurantCreatedInKitchenService %s", restaurantId), () ->
            given().
                    when().
                    get(kitchenRestaurantBaseUrl(Integer.toString(restaurantId))).
                    then().
                    statusCode(200));
  }

  private void verifyRestaurantCreatedInOrderService(int restaurantId) {
    Eventually.eventually(String.format("verifyRestaurantCreatedInOrderService %s", restaurantId), () ->
            given().
                    when().
                    get(orderRestaurantBaseUrl(Integer.toString(restaurantId))).
                    then().
                    statusCode(200));
  }

  private CreateOrderRequest newCreateOrderRequest(int consumerId, int restaurantId) {
    return new CreateOrderRequest(consumerId, restaurantId,
            new Address("9 Amazing View", null, "Oakland", "CA", "94612"),
            LocalDateTime.now(),
            Collections.singletonList(new CreateOrderRequest.LineItem(CHICKED_VINDALOO_MENU_ITEM_ID, 5)));
  }

  private int createOrder(int consumerId, int restaurantId) {
    Integer orderId =
            given().
                    body(newCreateOrderRequest(consumerId, restaurantId)).
                    contentType("application/json").
                    when().
                    post(orderBaseUrl()).
                    then().
                    statusCode(200).
                    extract().
                    path("orderId");

    assertNotNull(orderId);
    return orderId;
  }

  private void verifyOrderAuthorized(int orderId) {
    Eventually.eventually(String.format("verifyOrderApproved %s", orderId), () -> {
      String state = given().
              when().
              get(orderBaseUrl(Integer.toString(orderId))).
              then().
              statusCode(200)
              .extract().
                      path("orderInfo.state");
      assertEquals("APPROVED", state);
    });
  }


  private void verifyOrderHistoryUpdated(int orderId, int consumerId, String expectedState) {
    Eventually.eventually(String.format("verifyOrderHistoryUpdated %s", orderId), () -> {
      String state = given().
              when().
              get(orderHistoryBaseUrl() + "?consumerId=" + consumerId).
              then().
              statusCode(200)
              .body("orders[0].restaurantName", equalTo(RESTAURANT_NAME))
              .extract().
                      path("orders[0].status"); // TODO state?
      assertEquals(expectedState, state);
    });
  }

  private void noteCourierAvailable() {
    noteCourierAvailable(true);
  }

  private void noteCourierAvailable(boolean available) {
    assertEquals(200, send("carl", post(baseUrl(apiGatewayPort, "couriers", "me", "availability"),
            JSonMapper.toJson(new CourierAvailability(available)))).statusCode());
  }

  private void acceptTicket() {
    assertEquals(200, send("rita", post(kitchenServiceBaseUrl("tickets", Long.toString(orderId), "accept"),
            newTicketAcceptance())).statusCode());
  }

  private String newTicketAcceptance() {
    return JSonMapper.toJson(new TicketAcceptance(LocalDateTime.now().plusHours(9)));
  }

  private void assertOrderAssignedToCourier() {
    Eventually.eventually(() -> {
      HttpResponse<String> response = send("carl", get(deliveryServiceBaseUrl("deliveries", Long.toString(orderId))));
      assertEquals(200, response.statusCode());
      long assignedCourier = JsonPath.from(response.body()).getLong("assignedCourier");
      assertThat(assignedCourier).isGreaterThan(0);
    });

  }

}
