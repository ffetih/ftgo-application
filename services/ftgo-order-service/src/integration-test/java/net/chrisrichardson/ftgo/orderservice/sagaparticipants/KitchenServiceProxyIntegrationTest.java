package net.chrisrichardson.ftgo.orderservice.sagaparticipants;

import io.eventuate.common.json.mapper.JSonMapper;
import io.eventuate.tram.sagas.orchestration.CommandWithDestinationAndType;
import io.eventuate.tram.sagas.orchestration.SagaCommandProducer;
import io.eventuate.tram.sagas.spring.inmemory.TramSagaInMemoryConfiguration;
import io.eventuate.tram.sagas.spring.orchestration.SagaOrchestratorConfiguration;
import io.eventuate.tram.spring.testing.cloudcontract.ContractVerifierEventuateTramConfiguration;
import net.chrisrichardson.ftgo.kitchenservice.api.CreateTicket;
import net.chrisrichardson.ftgo.kitchenservice.api.CreateTicketReply;
import net.chrisrichardson.ftgo.kitchenservice.api.TicketDetails;
import net.chrisrichardson.ftgo.kitchenservice.api.TicketLineItem;
import net.chrisrichardson.ftgo.orderservice.OrderDetailsMother;
import net.chrisrichardson.ftgo.orderservice.sagas.createorder.CreateOrderSaga;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.spec.Contract;
import org.springframework.cloud.contract.stubrunner.StubFinder;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.verifier.messaging.internal.ContractVerifierMessage;
import org.springframework.cloud.contract.verifier.messaging.internal.ContractVerifierMessaging;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.junit4.SpringRunner;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

import static net.chrisrichardson.ftgo.orderservice.OrderDetailsMother.CHICKEN_VINDALOO_QUANTITY;
import static net.chrisrichardson.ftgo.orderservice.RestaurantMother.*;
import static org.junit.Assert.assertEquals;

@RunWith(SpringRunner.class)
@SpringBootTest(classes= KitchenServiceProxyIntegrationTest.TestConfiguration.class,
        webEnvironment= SpringBootTest.WebEnvironment.NONE)
@AutoConfigureStubRunner(ids =
        {"net.chrisrichardson.ftgo:ftgo-kitchen-service-contracts"}
        )
@DirtiesContext
public class KitchenServiceProxyIntegrationTest {


  @Configuration
  @EnableAutoConfiguration
  @Import({TramSagaInMemoryConfiguration.class, SagaOrchestratorConfiguration.class, ContractVerifierEventuateTramConfiguration.class})
  public static class TestConfiguration {

    @Bean
    public KitchenServiceProxy kitchenServiceProxy() {
      return new KitchenServiceProxy();
    }
  }

  @Autowired
  private SagaCommandProducer sagaCommandProducer;

  @Autowired
  private ContractVerifierMessaging<?> contractVerifierMessaging;

  @Autowired
  private StubFinder stubFinder;

  @Autowired
  private KitchenServiceProxy kitchenServiceProxy;

  @Test
  public void shouldSuccessfullyCreateTicket() throws Exception {
    CreateTicket command = new CreateTicket(AJANTA_ID, OrderDetailsMother.ORDER_ID,
            new TicketDetails(Collections.singletonList(new TicketLineItem(CHICKEN_VINDALOO_MENU_ITEM_ID, CHICKEN_VINDALOO, CHICKEN_VINDALOO_QUANTITY))));
    CreateTicketReply expectedReply = new CreateTicketReply(OrderDetailsMother.ORDER_ID);
    String sagaType = CreateOrderSaga.class.getName();

    String channel = kitchenServiceProxy.create.getCommandChannel();

    sagaCommandProducer.sendCommands(sagaType, "1",
            Collections.singletonList(CommandWithDestinationAndType.command(channel, null, command)), sagaType + "-reply");

    // the command that we send is the command in the contract
    Map<?, ?> expectedCommand = (Map<?, ?>) contract("createTicket").getMetadata().get("command");
    ContractVerifierMessage sent = contractVerifierMessaging.receive(channel);
    assertEquals(expectedCommand.get("type"), sent.getHeader("command_type"));
    assertEquals(JSonMapper.objectMapper.readTree((String) expectedCommand.get("body")),
            JSonMapper.objectMapper.readTree((String) sent.getPayload()));

    // we understand the reply in the contract
    stubFinder.trigger("createTicket");
    ContractVerifierMessage reply = contractVerifierMessaging.receive(sagaType + "-reply");
    assertEquals(expectedReply, JSonMapper.fromJson((String) reply.getPayload(), CreateTicketReply.class));
  }

  private Contract contract(String label) {
    return stubFinder.getContracts().values().stream()
            .flatMap(Collection::stream)
            .filter(contract -> label.equals(contract.getLabel()))
            .findFirst().get();
  }

}