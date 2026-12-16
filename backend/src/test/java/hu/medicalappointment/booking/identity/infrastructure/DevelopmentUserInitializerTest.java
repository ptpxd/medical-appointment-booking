package hu.medicalappointment.booking.identity.infrastructure;

import hu.medicalappointment.booking.identity.domain.User;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DevelopmentUserInitializerTest {
 private final UserJpaRepository users = mock(UserJpaRepository.class);
 private final DevelopmentUserInitializer initializer = new DevelopmentUserInitializer(users);

 @Test
 void createsMissingAccountsEvenWhenOtherUsersExist() {
  User patient = new User(UUID.randomUUID(), "patient@example.test", "existing", User.Role.PATIENT);
  when(users.findByEmail("patient@example.test")).thenReturn(Optional.of(patient));
  when(users.findByEmail("provider@example.test")).thenReturn(Optional.empty());

  initializer.initialize();

  ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
  verify(users).save(saved.capture());
  assertThat(saved.getValue().getEmail()).isEqualTo("provider@example.test");
  assertThat(saved.getValue().getRole()).isEqualTo(User.Role.PROVIDER);
 }

 @Test
 void leavesBothExistingAccountsUnchanged() {
  when(users.findByEmail("patient@example.test")).thenReturn(Optional.of(
      new User(UUID.randomUUID(), "patient@example.test", "existing", User.Role.PATIENT)));
  when(users.findByEmail("provider@example.test")).thenReturn(Optional.of(
      new User(UUID.randomUUID(), "provider@example.test", "existing", User.Role.PROVIDER)));

  initializer.initialize();

  verify(users, never()).save(any());
 }

 @Test
 void rejectsExistingAccountWithWrongRole() {
  when(users.findByEmail("patient@example.test")).thenReturn(Optional.of(
      new User(UUID.randomUUID(), "patient@example.test", "existing", User.Role.PROVIDER)));

  assertThatThrownBy(initializer::initialize).isInstanceOf(IllegalStateException.class)
      .hasMessageContaining("patient@example.test");
  verify(users, never()).save(any());
 }

 @Test
 void rejectsDisabledDevelopmentAccount() {
  User patient = new User(UUID.randomUUID(), "patient@example.test", "existing", User.Role.PATIENT);
  ReflectionTestUtils.setField(patient, "status", User.Status.DISABLED);
  when(users.findByEmail("patient@example.test")).thenReturn(Optional.of(patient));

  assertThatThrownBy(initializer::initialize).isInstanceOf(IllegalStateException.class)
      .hasMessageContaining("patient@example.test");
 }
}
