package net.chrisrichardson.ftgo.orderservice.messaging;

import net.chrisrichardson.ftgo.common.CommonJsonMapperInitializer;
import net.chrisrichardson.ftgo.orderservice.RestaurantMother;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerCreated;
import net.chrisrichardson.ftgo.orderservice.domain.Consumer;
import net.chrisrichardson.ftgo.orderservice.domain.ConsumerRepository;
import net.chrisrichardson.ftgo.orderservice.domain.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static io.eventuate.tram.testing.DomainEventHandlerUnitTestSupport.given;
import static net.chrisrichardson.ftgo.orderservice.RestaurantMother.AJANTA_ID;
import static net.chrisrichardson.ftgo.orderservice.RestaurantMother.AJANTA_RESTAURANT_NAME;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

public class OrderEventConsumerTest {

  private OrderService orderService;
  private ConsumerRepository consumerRepository;
  private OrderEventConsumer orderEventConsumer;

  @BeforeEach
  public void setUp() {
    orderService = mock(OrderService.class);
    consumerRepository = mock(ConsumerRepository.class);
    orderEventConsumer = new OrderEventConsumer(orderService, consumerRepository);
  }

  @Test
  public void shouldRememberTheUserOfAConsumer() {
    given().
            eventHandlers(orderEventConsumer.domainEventHandlers()).
    when().
            aggregate("net.chrisrichardson.ftgo.consumerservice.domain.Consumer", 7L).
            publishes(new ConsumerCreated("alice")).
    then().
       verify(() -> {
         ArgumentCaptor<Consumer> consumer = ArgumentCaptor.forClass(Consumer.class);
         verify(consumerRepository).save(consumer.capture());
         assertEquals(7L, consumer.getValue().getId());
         assertEquals("alice", consumer.getValue().getUserId());
       });
  }

  @Test
  public void shouldCreateMenu() {

    CommonJsonMapperInitializer.registerMoneyModule();

    given().
            eventHandlers(orderEventConsumer.domainEventHandlers()).
    when().
            aggregate("net.chrisrichardson.ftgo.restaurantservice.domain.Restaurant", AJANTA_ID).
            publishes(RestaurantMother.makeAjantaRestaurantCreatedEvent()).
    then().
       verify(() ->
         verify(orderService).createMenu(AJANTA_ID, AJANTA_RESTAURANT_NAME, RestaurantMother.AJANTA_RESTAURANT_MENU_ITEMS))
    ;

  }

}