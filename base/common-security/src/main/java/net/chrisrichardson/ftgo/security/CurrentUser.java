package net.chrisrichardson.ftgo.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

/** The user who sent the request. The id is "sub" in the token, it never changes. */
public class CurrentUser {

  public String getId() {
    return SecurityContextHolder.getContext().getAuthentication().getName();
  }

  /** Answers 403 for everybody else. An unknown owner (null) means nobody has access. */
  public void mustBe(String ownerId) {
    if (!getId().equals(ownerId)) {
      throw new AccessDeniedException("not the owner");
    }
  }

}
