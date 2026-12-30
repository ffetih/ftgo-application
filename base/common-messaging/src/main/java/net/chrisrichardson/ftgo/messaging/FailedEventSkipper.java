package net.chrisrichardson.ftgo.messaging;

import io.eventuate.tram.consumer.common.MessageHandlerDecorator;
import io.eventuate.tram.consumer.common.MessageHandlerDecoratorChain;
import io.eventuate.tram.events.common.EventMessageHeaders;
import io.eventuate.tram.messaging.common.Message;
import io.eventuate.tram.messaging.common.SubscriberIdAndMessage;
import io.eventuate.tram.messaging.consumer.BuiltInMessageHandlerDecoratorOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InterruptedIOException;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * An exception in an event handler stops the Kafka consumer of the service. This class tries the event again
 * a few times, then writes it to the log and goes on with the next one.
 *
 * Commands are left alone: a command handler that fails already sends a failure reply.
 */
public class FailedEventSkipper implements MessageHandlerDecorator {

  // The database is away, the event itself is fine
  private static final List<Class<? extends Exception>> CONNECTION_PROBLEMS = List.of(
          SQLTransientConnectionException.class, SQLNonTransientConnectionException.class, SQLRecoverableException.class,
          SocketException.class, UnknownHostException.class, InterruptedIOException.class);

  private final Logger logger = LoggerFactory.getLogger(getClass());
  private final AtomicLong skippedEvents = new AtomicLong();
  private final int maxAttempts;
  private final Duration delay;

  public FailedEventSkipper(int maxAttempts, Duration delay) {
    this.maxAttempts = maxAttempts;
    this.delay = delay;
  }

  @Override
  public void accept(SubscriberIdAndMessage subscriberIdAndMessage, MessageHandlerDecoratorChain chain) {
    Message message = subscriberIdAndMessage.getMessage();
    if (!message.hasHeader(EventMessageHeaders.EVENT_TYPE)) {
      chain.invokeNext(subscriberIdAndMessage);
      return;
    }

    int attempts = 0;
    while (true) {
      try {
        chain.invokeNext(subscriberIdAndMessage);
        return;
      } catch (Exception e) {
        if (isConnectionProblem(e)) {
          logger.warn("No connection, event {} waits", message.getId());
        } else if (++attempts >= maxAttempts) {
          skippedEvents.incrementAndGet();
          logger.error("Skipped event after {} attempts: subscriber={} headers={} payload={}",
                  attempts, subscriberIdAndMessage.getSubscriberId(), message.getHeaders(), message.getPayload(), e);
          return;
        }
        waitBeforeNextAttempt(e);
      }
    }
  }

  // Before the duplicate detection, so that every attempt gets its own transaction
  @Override
  public int getOrder() {
    return BuiltInMessageHandlerDecoratorOrder.DUPLICATE_DETECTING_MESSAGE_HANDLER_DECORATOR - 50;
  }

  public long getSkippedEvents() {
    return skippedEvents.get();
  }

  private boolean isConnectionProblem(Throwable e) {
    for (Throwable t = e; t != null; t = t.getCause()) {
      Throwable current = t;
      if (CONNECTION_PROBLEMS.stream().anyMatch(type -> type.isInstance(current)))
        return true;
    }
    return false;
  }

  private void waitBeforeNextAttempt(Exception e) {
    try {
      Thread.sleep(delay);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Stopped before the event was handled", e);
    }
  }

}
