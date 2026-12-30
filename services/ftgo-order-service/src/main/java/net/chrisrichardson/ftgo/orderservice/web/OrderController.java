package net.chrisrichardson.ftgo.orderservice.web;

import jakarta.validation.Valid;
import net.chrisrichardson.ftgo.orderservice.api.web.CreateOrderRequest;
import net.chrisrichardson.ftgo.orderservice.api.web.CreateOrderResponse;
import net.chrisrichardson.ftgo.orderservice.api.web.ReviseOrderRequest;
import net.chrisrichardson.ftgo.orderservice.domain.*;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

import static java.util.stream.Collectors.toList;

@RestController
@RequestMapping(path = "/orders")
public class OrderController {

  private OrderService orderService;

  private OrderRepository orderRepository;


  private ConsumerRepository consumerRepository;

  private CurrentUser currentUser;

  public OrderController(OrderService orderService, OrderRepository orderRepository,
                         ConsumerRepository consumerRepository, CurrentUser currentUser) {
    this.orderService = orderService;
    this.orderRepository = orderRepository;
    this.consumerRepository = consumerRepository;
    this.currentUser = currentUser;
  }

  private void checkOwnerOfConsumer(long consumerId) {
    currentUser.mustBe(consumerRepository.findById(consumerId).map(Consumer::getUserId).orElse(null));
  }

  private void checkOwnerOfOrder(long orderId) {
    orderRepository.findById(orderId).ifPresent(order -> checkOwnerOfConsumer(order.getConsumerId()));
  }

  @RequestMapping(method = RequestMethod.POST)
  public CreateOrderResponse create(@Valid @RequestBody CreateOrderRequest request) {
    checkOwnerOfConsumer(request.getConsumerId());
    Order order = orderService.createOrder(request.getConsumerId(),
            request.getRestaurantId(),
            new DeliveryInformation(request.getDeliveryTime(), request.getDeliveryAddress()),
            request.getLineItems().stream().map(x -> new MenuItemIdAndQuantity(x.getMenuItemId(), x.getQuantity())).collect(toList())
    );
    return new CreateOrderResponse(order.getId());
  }


  @RequestMapping(path = "/{orderId}", method = RequestMethod.GET)
  public ResponseEntity<GetOrderResponse> getOrder(@PathVariable long orderId) {
    Optional<Order> order = orderRepository.findById(orderId);
    order.ifPresent(o -> checkOwnerOfConsumer(o.getConsumerId()));
    return order.map(o -> new ResponseEntity<>(makeGetOrderResponse(o), HttpStatus.OK)).orElseGet(() -> new ResponseEntity<>(HttpStatus.NOT_FOUND));
  }

  private GetOrderResponse makeGetOrderResponse(Order order) {
    return new GetOrderResponse(order.getId(), order.getState(), order.getOrderTotal());
  }

  @RequestMapping(path = "/{orderId}/cancel", method = RequestMethod.POST)
  public ResponseEntity<GetOrderResponse> cancel(@PathVariable long orderId) {
    checkOwnerOfOrder(orderId);
    try {
      Order order = orderService.cancel(orderId);
      return new ResponseEntity<>(makeGetOrderResponse(order), HttpStatus.OK);
    } catch (OrderNotFoundException e) {
      return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }
  }

  @RequestMapping(path = "/{orderId}/revise", method = RequestMethod.POST)
  public ResponseEntity<GetOrderResponse> revise(@PathVariable long orderId, @Valid @RequestBody ReviseOrderRequest request) {
    checkOwnerOfOrder(orderId);
    try {
      Order order = orderService.reviseOrder(orderId, new OrderRevision(Optional.empty(), request.getRevisedOrderLineItems()));
      return new ResponseEntity<>(makeGetOrderResponse(order), HttpStatus.OK);
    } catch (OrderNotFoundException e) {
      return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }
  }

}
