package hu.medicalappointment.booking.common.application;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailLinkSignerTest {
 private static final String KEY = "ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==";

 @Test
 void tokensAreBoundToPurposeAndIdentifier() {
  var signer = new EmailLinkSigner(true, KEY, "https://example.test/", false);
  UUID id = UUID.randomUUID();
  String confirm = signer.token(EmailLinkSigner.Purpose.BOOKING_CONFIRM, id);
  assertThat(signer.verify(EmailLinkSigner.Purpose.BOOKING_CONFIRM, id, confirm)).isTrue();
  assertThat(signer.verify(EmailLinkSigner.Purpose.BOOKING_MANAGE, id, confirm)).isFalse();
  assertThat(signer.verify(EmailLinkSigner.Purpose.BOOKING_CONFIRM, UUID.randomUUID(), confirm)).isFalse();
  assertThat(signer.verify(EmailLinkSigner.Purpose.BOOKING_CONFIRM, id, confirm + "x")).isFalse();
  assertThat(signer.verify(EmailLinkSigner.Purpose.BOOKING_CONFIRM, id, null)).isFalse();
  assertThat(signer.link("/bookings/confirm", EmailLinkSigner.Purpose.BOOKING_CONFIRM, id))
      .isEqualTo("https://example.test/bookings/confirm?id=" + id + "&token=" + confirm);
 }

 @Test
 void enabledFeatureRequiresStrongKeyAndHttpsUnlessExplicitlyAllowed() {
  assertThatThrownBy(() -> new EmailLinkSigner(true, "", "https://example.test", false).checkConfiguration())
      .isInstanceOf(IllegalStateException.class);
  assertThatThrownBy(() -> new EmailLinkSigner(true, "c2hvcnQ=", "https://example.test", false).checkConfiguration())
      .isInstanceOf(IllegalStateException.class);
  assertThatThrownBy(() -> new EmailLinkSigner(true, KEY, "http://example.test", false).checkConfiguration())
      .isInstanceOf(IllegalStateException.class);
  new EmailLinkSigner(true, KEY, "http://localhost:8080", true).checkConfiguration();
  new EmailLinkSigner(false, "", "", false).checkConfiguration();
  assertThat(new EmailLinkSigner(false, "", "", false).verify(EmailLinkSigner.Purpose.BOOKING_MANAGE, UUID.randomUUID(), "x")).isFalse();
 }
}
