package net.chrisrichardson.ftgo.kitchenservice.contract;

import io.eventuate.tram.messaging.producer.MessageBuilder;
import io.eventuate.tram.messaging.producer.MessageProducer;
import io.eventuate.tram.spring.testing.cloudcontract.ContractVerifierEventuateTramConfiguration;
import net.chrisrichardson.ftgo.kitchenservice.api.TicketDetails;
import net.chrisrichardson.ftgo.kitchenservice.domain.KitchenService;
import net.chrisrichardson.ftgo.kitchenservice.domain.Ticket;
import net.chrisrichardson.ftgo.kitchenservice.messagehandlers.KitchenServiceMessageHandlersConfiguration;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.cloud.contract.verifier.messaging.boot.AutoConfigureMessageVerifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = MessagingBase.TestConfiguration.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureMessageVerifier
public abstract class MessagingBase {

  @Configuration
  @EnableAutoConfiguration
  @Import({KitchenServiceMessageHandlersConfiguration.class, ContractVerifierEventuateTramConfiguration.class})
  public static class TestConfiguration {

  }

  private static final String SAGA_TYPE = "net.chrisrichardson.ftgo.orderservice.sagas.createorder.CreateOrderSaga";

  @Autowired
  private MessageProducer messageProducer;

  @MockitoBean
  private KitchenService kitchenService;

  // The scan of the domain package also finds the configuration of KitchenServiceInMemoryIntegrationTest,
  // and that one brings the controllers. Without a web server there is no CurrentUser for them.
  @MockitoBean
  private CurrentUser currentUser;

  @BeforeEach
  public void setup() {
     reset(kitchenService);
     when(kitchenService.createTicket(eq(1L), eq(99L), any(TicketDetails.class)))
             .thenReturn(new Ticket(1L, 99L, new TicketDetails(Collections.emptyList())));
  }

  // called by the generated tests with the command from the contract
  protected void sendCommand(String type, String body) {
    messageProducer.send("kitchenService", MessageBuilder.withPayload(body)
            .withHeader("command_type", type)
            .withHeader("command_saga_type", SAGA_TYPE)
            .withHeader("command_saga_id", "0000000000000001-0000000000000001")
            .withHeader("command_reply_to", SAGA_TYPE + "-reply")
            .build());
  }

}
