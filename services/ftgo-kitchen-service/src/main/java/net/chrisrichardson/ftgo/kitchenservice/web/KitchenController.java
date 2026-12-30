package net.chrisrichardson.ftgo.kitchenservice.web;

import jakarta.validation.Valid;
import net.chrisrichardson.ftgo.common.UnsupportedStateTransitionException;
import net.chrisrichardson.ftgo.kitchenservice.api.TicketLineItem;
import net.chrisrichardson.ftgo.kitchenservice.api.web.TicketAcceptance;
import net.chrisrichardson.ftgo.kitchenservice.domain.KitchenService;
import net.chrisrichardson.ftgo.kitchenservice.domain.Ticket;
import net.chrisrichardson.ftgo.kitchenservice.domain.TicketState;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@PreAuthorize("hasRole('restaurant')")
public class KitchenController {

  public record TicketResponse(long id, long restaurantId, TicketState state, LocalDateTime readyBy,
                               List<TicketLineItem> lineItems) {
  }

  private KitchenService kitchenService;
  private CurrentUser currentUser;

  public KitchenController(KitchenService kitchenService, CurrentUser currentUser) {
    this.kitchenService = kitchenService;
    this.currentUser = currentUser;
  }

  @RequestMapping(path="/tickets", method= RequestMethod.GET)
  public List<TicketResponse> getMyTickets() {
    return kitchenService.findTicketsOfOwner(currentUser.getId()).stream().map(this::makeTicketResponse).toList();
  }

  @RequestMapping(path="/tickets/{ticketId}/accept", method= RequestMethod.POST)
  public void acceptTicket(@PathVariable long ticketId, @Valid @RequestBody TicketAcceptance ticketAcceptance) {
    // the role says "a restaurant", this says "the restaurant of this ticket"
    currentUser.mustBe(kitchenService.findOwnerOfTicket(ticketId).orElse(null));
    kitchenService.accept(ticketId, ticketAcceptance.getReadyBy());
  }

  // for example the ticket is already accepted, or the order was cancelled in the meantime
  @ExceptionHandler(UnsupportedStateTransitionException.class)
  @ResponseStatus(HttpStatus.CONFLICT)
  public void ticketIsInAnotherState() {
  }

  private TicketResponse makeTicketResponse(Ticket ticket) {
    return new TicketResponse(ticket.getId(), ticket.getRestaurantId(), ticket.getState(), ticket.getReadyBy(),
            ticket.getLineItems());
  }
}
