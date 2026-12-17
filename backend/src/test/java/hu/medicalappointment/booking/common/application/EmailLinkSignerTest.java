package hu.medicalappointment.booking.common.application;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailLinkSignerTest {
 private static final String KEY = "ZGV2LW9ubHktZW1haWwtbGluay1rZXktMzItYnl0ZXMhIQ==";

 @Test
 void tokensAreBoundToPurposeAndIdentifier() {
  var signer = new EmailLinkSigner(true, KEY, "https://example.test/", false, "");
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
  assertThatThrownBy(() -> new EmailLinkSigner(true, "", "https://example.test", false, "").checkConfiguration())
      .isInstanceOf(IllegalStateException.class);
  assertThatThrownBy(() -> new EmailLinkSigner(true, "c2hvcnQ=", "https://example.test", false, "").checkConfiguration())
      .isInstanceOf(IllegalStateException.class);
  assertThatThrownBy(() -> new EmailLinkSigner(true, KEY, "http://example.test", false, "").checkConfiguration())
      .isInstanceOf(IllegalStateException.class);
  new EmailLinkSigner(true, KEY, "http://localhost:8080", true, "").checkConfiguration();
  new EmailLinkSigner(false, "", "", false, "").checkConfiguration();
  assertThat(new EmailLinkSigner(false, "", "", false, "").verify(EmailLinkSigner.Purpose.BOOKING_MANAGE, UUID.randomUUID(), "x")).isFalse();
 }

 @Test
 void appLinkUsesSameRouteAndTokenWhenConfigured() {
  UUID id = UUID.randomUUID();
  var web = new EmailLinkSigner(true, KEY, "https://example.test", false, "http://localhost:8081/");
  String token = web.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, id);
  assertThat(web.appLink("/bookings/manage", EmailLinkSigner.Purpose.BOOKING_MANAGE, id))
      .contains("http://localhost:8081/bookings/manage?id=" + id + "&token=" + token);
  var scheme = new EmailLinkSigner(true, KEY, "https://example.test", false, "idopontfoglalo://");
  scheme.checkConfiguration();
  web.checkConfiguration();
  assertThat(scheme.appLink("/bookings/manage", EmailLinkSigner.Purpose.BOOKING_MANAGE, id))
      .contains("idopontfoglalo://bookings/manage?id=" + id + "&token=" + token);
  assertThat(new EmailLinkSigner(true, KEY, "https://example.test", false, "")
      .appLink("/bookings/manage", EmailLinkSigner.Purpose.BOOKING_MANAGE, id)).isEmpty();
 }

 @Test
 void invalidAppBaseUrlStopsStartup() {
  for (String invalid : new String[] {"localhost:8081/x", "https://", "http://", "https://app.test/?x=1", "idopontfoglalo://bookings"}) {
   assertThatThrownBy(() -> new EmailLinkSigner(true, KEY, "https://example.test", false, invalid).checkConfiguration())
       .as(invalid).isInstanceOf(IllegalStateException.class);
  }
 }
}
