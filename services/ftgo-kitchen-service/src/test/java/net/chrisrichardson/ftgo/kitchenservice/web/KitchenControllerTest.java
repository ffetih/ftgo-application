package net.chrisrichardson.ftgo.kitchenservice.web;

import net.chrisrichardson.ftgo.common.UnsupportedStateTransitionException;
import net.chrisrichardson.ftgo.kitchenservice.domain.KitchenService;
import net.chrisrichardson.ftgo.kitchenservice.domain.TicketState;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class KitchenControllerTest {

  private KitchenService kitchenService = mock(KitchenService.class);

  @Test
  public void shouldAcceptTicket() throws Exception {
    LocalDateTime readyBy = LocalDateTime.now().plusHours(1);
    accept("{\"readyBy\": \"" + readyBy + "\"}", 200);
    verify(kitchenService).accept(99L, readyBy);
  }

  @Test
  public void shouldRejectTimeInThePast() throws Exception {
    accept("{\"readyBy\": \"" + LocalDateTime.now().minusHours(1) + "\"}", 400);
    verifyNoInteractions(kitchenService);
  }

  @Test
  public void shouldRejectMissingTime() throws Exception {
    accept("{}", 400);
    verifyNoInteractions(kitchenService);
  }

  @Test
  public void shouldAnswerConflictWhenTicketIsAlreadyAccepted() throws Exception {
    doThrow(new UnsupportedStateTransitionException(TicketState.ACCEPTED)).when(kitchenService).accept(anyLong(), any());
    accept("{\"readyBy\": \"" + LocalDateTime.now().plusHours(1) + "\"}", 409);
  }

  private void accept(String body, int expectedStatus) throws Exception {
    MockMvcBuilders.standaloneSetup(new KitchenController(kitchenService, mock(CurrentUser.class))).build()
            .perform(post("/tickets/99/accept").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().is(expectedStatus));
  }

}
