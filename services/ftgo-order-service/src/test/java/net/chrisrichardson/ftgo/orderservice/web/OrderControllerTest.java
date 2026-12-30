package net.chrisrichardson.ftgo.orderservice.web;

import net.chrisrichardson.ftgo.common.CommonJsonMapperInitializer;
import net.chrisrichardson.ftgo.common.RevisedOrderLineItem;
import net.chrisrichardson.ftgo.orderservice.OrderDetailsMother;
import net.chrisrichardson.ftgo.orderservice.api.web.CreateOrderRequest;
import net.chrisrichardson.ftgo.orderservice.api.web.ReviseOrderRequest;
import net.chrisrichardson.ftgo.orderservice.domain.ConsumerRepository;
import net.chrisrichardson.ftgo.orderservice.domain.InvalidMenuItemIdException;
import net.chrisrichardson.ftgo.orderservice.domain.OrderRepository;
import net.chrisrichardson.ftgo.orderservice.domain.OrderService;
import net.chrisrichardson.ftgo.orderservice.domain.RestaurantNotFoundException;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder;

import java.util.List;
import java.util.Optional;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static net.chrisrichardson.ftgo.orderservice.OrderDetailsMother.CHICKEN_VINDALOO_ORDER;
import static net.chrisrichardson.ftgo.orderservice.OrderDetailsMother.CHICKEN_VINDALOO_ORDER_TOTAL;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class OrderControllerTest {

  private OrderService orderService;
  private OrderRepository orderRepository;
  private OrderController orderController;

  private OrderController newOrderController() {
    return new OrderController(orderService, orderRepository, mock(ConsumerRepository.class), mock(CurrentUser.class));
  }

  @BeforeEach
  public void setUp() {
    orderService = mock(OrderService.class);
    orderRepository = mock(OrderRepository.class);
    orderController = newOrderController();
  }


  @Test
  public void shouldFindOrder() {

    when(orderRepository.findById(1L)).thenReturn(Optional.of(CHICKEN_VINDALOO_ORDER));

    given().
            standaloneSetup(configureControllers(orderController)).
    when().
            get("/orders/1").
    then().
            statusCode(200).
            body("orderId", equalTo(new Long(OrderDetailsMother.ORDER_ID).intValue())).
            body("state", equalTo(OrderDetailsMother.CHICKEN_VINDALOO_ORDER_STATE.name())).
            body("orderTotal", equalTo(CHICKEN_VINDALOO_ORDER_TOTAL.asString()))
    ;
  }

  @Test
  public void shouldFindNotOrder() {
    when(orderRepository.findById(1L)).thenReturn(Optional.empty());

    given().
            standaloneSetup(configureControllers(newOrderController())).
    when().
            get("/orders/1").
    then().
            statusCode(404)
    ;
  }

  @Test
  public void shouldRejectOrderWithoutLineItems() {
    shouldAnswer(400, "/orders", newCreateOrderRequest());
    verifyNoInteractions(orderService);
  }

  @Test
  public void shouldRejectNegativeQuantity() {
    shouldAnswer(400, "/orders", newCreateOrderRequest(new CreateOrderRequest.LineItem("1", -5)));
    shouldAnswer(400, "/orders/1/revise", new ReviseOrderRequest(List.of(new RevisedOrderLineItem(-5, "1"))));
    verifyNoInteractions(orderService);
  }

  @Test
  public void shouldNotFindRestaurant() {
    when(orderService.createOrder(anyLong(), anyLong(), any(), any())).thenThrow(new RestaurantNotFoundException(1));
    shouldAnswer(404, "/orders", newCreateOrderRequest(new CreateOrderRequest.LineItem("1", 5)));
  }

  @Test
  public void shouldRejectUnknownMenuItem() {
    when(orderService.createOrder(anyLong(), anyLong(), any(), any())).thenThrow(new InvalidMenuItemIdException("1"));
    shouldAnswer(400, "/orders", newCreateOrderRequest(new CreateOrderRequest.LineItem("1", 5)));
  }

  private CreateOrderRequest newCreateOrderRequest(CreateOrderRequest.LineItem... lineItems) {
    return new CreateOrderRequest(1, 1, OrderDetailsMother.DELIVERY_ADDRESS, OrderDetailsMother.DELIVERY_TIME, List.of(lineItems));
  }

  private void shouldAnswer(int expectedStatus, String path, Object request) {
    given().
            standaloneSetup(configureControllers(orderController)).
            contentType("application/json").
            body(CommonJsonMapperInitializer.registerMoneyModule().writeValueAsString(request)).
    when().
            post(path).
    then().
            statusCode(expectedStatus)
    ;
  }

  private StandaloneMockMvcBuilder configureControllers(Object... controllers) {
    JacksonJsonHttpMessageConverter converter = new JacksonJsonHttpMessageConverter(CommonJsonMapperInitializer.registerMoneyModule());
    return MockMvcBuilders.standaloneSetup(controllers).setMessageConverters(converter);
  }

}