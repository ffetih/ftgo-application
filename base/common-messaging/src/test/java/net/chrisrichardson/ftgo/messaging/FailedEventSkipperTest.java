package net.chrisrichardson.ftgo.messaging;

import io.eventuate.tram.consumer.common.DecoratedMessageHandlerFactory;
import io.eventuate.tram.consumer.common.DuplicateDetectingMessageHandlerDecorator;
import io.eventuate.tram.consumer.common.DuplicateMessageDetector;
import io.eventuate.tram.events.common.EventMessageHeaders;
import io.eventuate.tram.messaging.common.Message;
import io.eventuate.tram.messaging.common.SubscriberIdAndMessage;
import io.eventuate.tram.messaging.consumer.MessageHandler;
import io.eventuate.tram.messaging.producer.MessageBuilder;
import org.junit.jupiter.api.Test;

import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class FailedEventSkipperTest {

  private final FailedEventSkipper skipper = new FailedEventSkipper(3, Duration.ofMillis(1));
  private int transactions;
  private int calls;

  @Test
  public void shouldSkipEventThatAlwaysFails() {
    receive(event(), message -> {
      calls++;
      throw new IllegalArgumentException("unknown restaurant");
    });

    assertEquals(3, calls);
    assertEquals(3, transactions);
    assertEquals(1, skipper.getSkippedEvents());
  }

  @Test
  public void shouldTryAgain() {
    receive(event(), message -> {
      if (++calls < 3)
        throw new IllegalArgumentException("the restaurant is not here yet");
    });

    assertEquals(3, calls);
    assertEquals(0, skipper.getSkippedEvents());
  }

  @Test
  public void shouldNotSkipEventWhenTheDatabaseIsAway() {
    receive(event(), message -> {
      if (++calls < 10)
        throw new RuntimeException(new SQLTransientConnectionException("no connection"));
    });

    assertEquals(10, calls);
    assertEquals(0, skipper.getSkippedEvents());
  }

  @Test
  public void shouldLeaveCommandsAlone() {
    Message command = MessageBuilder.withPayload("{}").withHeader(Message.ID, "1").build();

    assertThrows(IllegalArgumentException.class, () -> receive(command, message -> {
      calls++;
      throw new IllegalArgumentException();
    }));

    assertEquals(1, calls);
    assertEquals(0, skipper.getSkippedEvents());
  }

  private Message event() {
    return MessageBuilder.withPayload("{}")
            .withHeader(Message.ID, "1")
            .withHeader(EventMessageHeaders.EVENT_TYPE, "OrderCreatedEvent")
            .build();
  }

  private void receive(Message message, MessageHandler handler) {
    DuplicateMessageDetector detector = new DuplicateMessageDetector() {
      @Override
      public boolean isDuplicate(String consumerId, String messageId) {
        return false;
      }

      @Override
      public void doWithMessage(SubscriberIdAndMessage subscriberIdAndMessage, Runnable callback) {
        transactions++;
        callback.run();
      }
    };
    new DecoratedMessageHandlerFactory(new ArrayList<>(List.of(new DuplicateDetectingMessageHandlerDecorator(detector), skipper)))
            .decorate(handler)
            .accept(new SubscriberIdAndMessage("test", message));
  }

}
