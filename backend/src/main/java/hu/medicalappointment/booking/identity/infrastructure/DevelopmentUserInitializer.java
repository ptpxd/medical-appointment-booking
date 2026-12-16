package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.identity.domain.User;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
@Profile("dev")
public class DevelopmentUserInitializer {
 private final UserJpaRepository users;

 public DevelopmentUserInitializer(UserJpaRepository users) {
  this.users = users;
 }

 @EventListener(ApplicationReadyEvent.class)
 @Transactional
 public void initialize() {
  ensureUser("patient@example.test", User.Role.PATIENT);
  ensureUser("provider@example.test", User.Role.PROVIDER);
 }

 private void ensureUser(String email, User.Role role) {
  users.findByEmail(email).ifPresentOrElse(user -> {
   if (user.getRole() != role || user.getStatus() != User.Status.ACTIVE) {
    throw new IllegalStateException("Development user has an incompatible role or status: " + email);
   }
  }, () -> users.save(new User(UUID.randomUUID(), email, "{bcrypt-dev-only}", role)));
 }
}
