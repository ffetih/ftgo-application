package net.chrisrichardson.ftgo.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class CurrentUserTest {

  private final CurrentUser currentUser = new CurrentUser();

  @BeforeEach
  public void logIn() {
    SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("alice", null));
  }

  @AfterEach
  public void logOut() {
    SecurityContextHolder.clearContext();
  }

  @Test
  public void shouldAcceptTheOwner() {
    assertDoesNotThrow(() -> currentUser.mustBe("alice"));
  }

  @Test
  public void shouldRejectEverybodyElse() {
    assertThrows(AccessDeniedException.class, () -> currentUser.mustBe("bob"));
    assertThrows(AccessDeniedException.class, () -> currentUser.mustBe(null));
  }

}
