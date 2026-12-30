package net.chrisrichardson.ftgo.kitchenservice.domain;

import net.chrisrichardson.ftgo.common.UnsupportedStateTransitionException;
import net.chrisrichardson.ftgo.kitchenservice.api.TicketDetails;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class TicketTest {

  @Test
  public void shouldAcceptOnlyOnce() {
    LocalDateTime readyBy = LocalDateTime.now().plusHours(1);
    Ticket ticket = new Ticket(1, 2L, new TicketDetails());
    ticket.confirmCreate();
    assertEquals(TicketState.AWAITING_ACCEPTANCE, ticket.getState());

    ticket.accept(readyBy);
    assertEquals(TicketState.ACCEPTED, ticket.getState());

    assertThrows(UnsupportedStateTransitionException.class, () -> ticket.accept(readyBy));
  }

  @Test
  public void shouldCancelCreate() {
    Ticket ticket = new Ticket(1, 2L, new TicketDetails());
    ticket.cancelCreate();
    assertEquals(TicketState.CANCELLED, ticket.getState());

    assertThrows(UnsupportedStateTransitionException.class, ticket::confirmCreate);
  }

}
