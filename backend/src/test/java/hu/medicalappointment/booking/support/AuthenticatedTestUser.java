package hu.medicalappointment.booking.support;

import hu.medicalappointment.booking.identity.domain.User;
import hu.medicalappointment.booking.identity.infrastructure.DatabaseSecurityConfiguration.VersionedUserDetails;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

public final class AuthenticatedTestUser {
 private AuthenticatedTestUser() {}

 public static RequestPostProcessor versionedUser(String email, User.Role role) {
  return user(new VersionedUserDetails(email, "unused", role, true, 0));
 }
}
