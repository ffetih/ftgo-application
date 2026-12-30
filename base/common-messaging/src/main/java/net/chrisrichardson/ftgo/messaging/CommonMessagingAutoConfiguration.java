package net.chrisrichardson.ftgo.messaging;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;

import java.time.Duration;

/**
 * Every service that has this module on its classpath survives an event it cannot handle.
 */
@AutoConfiguration
public class CommonMessagingAutoConfiguration {

  @Bean
  public FailedEventSkipper failedEventSkipper() {
    return new FailedEventSkipper(5, Duration.ofSeconds(1));
  }

  // Stays UP: the service still works, and a restart would not bring the event back
  @Bean
  public HealthIndicator skippedEventsHealthIndicator(FailedEventSkipper failedEventSkipper) {
    return () -> Health.up().withDetail("count", failedEventSkipper.getSkippedEvents()).build();
  }

}
