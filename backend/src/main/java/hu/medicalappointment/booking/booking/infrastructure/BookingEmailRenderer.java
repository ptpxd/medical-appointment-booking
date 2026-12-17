package hu.medicalappointment.booking.booking.infrastructure;

import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.catalog.infrastructure.ServiceOfferingJpaRepository;
import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailMessageRenderer;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** A vendégfoglalás leveleinek magyar szövege; a hivatkozások küldéskor készülnek. */
@Component
public class BookingEmailRenderer implements EmailMessageRenderer {
 private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy. MM. dd. HH:mm");
 private final BookingJpaRepository bookings;
 private final ProviderProfileJpaRepository profiles;
 private final ServiceOfferingJpaRepository services;
 private final EmailLinkSigner links;

 public BookingEmailRenderer(BookingJpaRepository bookings, ProviderProfileJpaRepository profiles,
     ServiceOfferingJpaRepository services, EmailLinkSigner links) {
  this.bookings = bookings;
  this.profiles = profiles;
  this.services = services;
  this.links = links;
 }

 @Override
 public Set<String> kinds() {
  return Set.of(GuestBookingService.CONFIRM_EMAIL, GuestBookingService.MANAGE_EMAIL, GuestBookingService.LIST_EMAIL,
      GuestBookingService.RESCHEDULED_EMAIL);
 }

 @Override
 public Optional<EmailMessage> render(String kind, UUID referenceId, String recipientEmail) {
  OffsetDateTime now = OffsetDateTime.now();
  return switch (kind) {
   case GuestBookingService.CONFIRM_EMAIL -> bookings.findById(referenceId)
       .filter(booking -> booking.awaitsConfirmation(now))
       .map(booking -> new EmailMessage("Erősítse meg időpontfoglalását", """
           Kedves %s!

           Időpontot kért:
           %s

           A foglalás csak megerősítés után érvényes. Kérjük, %s-ig erősítse meg ezen a hivatkozáson:
           %s

           Ha nem Ön kérte, hagyja figyelmen kívül ezt a levelet; az időpont a határidő után felszabadul.
           """.formatted(booking.getGuestName(), describe(booking), format(booking.getConfirmationExpiresAt(), booking),
           links.linkWithApp("/bookings/confirm", EmailLinkSigner.Purpose.BOOKING_CONFIRM, booking.getId()))));
   case GuestBookingService.MANAGE_EMAIL -> bookings.findById(referenceId)
       .filter(booking -> booking.getStatus() == Booking.Status.CONFIRMED)
       .map(booking -> new EmailMessage("Időpontfoglalás visszaigazolása", """
           Kedves %s!

           Foglalását megerősítettük:
           %s

           A foglalás részleteit ezen a hivatkozáson tekintheti meg, és szükség esetén lemondhatja:
           %s

           Kérjük, őrizze meg ezt a levelet.
           """.formatted(booking.getGuestName(), describe(booking), manageLink(booking))));
   case GuestBookingService.RESCHEDULED_EMAIL -> bookings.findById(referenceId)
       .filter(booking -> booking.getStatus() == Booking.Status.CONFIRMED && booking.getPreviousStartsAt() != null)
       .map(booking -> new EmailMessage("Időpontja módosult", """
           Kedves %s!

           Foglalását áthelyeztük.
           Korábbi időpont: %s

           Az új foglalás:
           %s

           A foglalást ezen a hivatkozáson tekintheti meg, módosíthatja vagy mondhatja le:
           %s
           """.formatted(booking.getGuestName(), format(booking.getPreviousStartsAt(), booking), describe(booking),
           manageLink(booking))));
   case GuestBookingService.LIST_EMAIL -> {
    List<Booking> upcoming = bookings.findByGuestEmailAndStatusInAndStartsAtAfterOrderByStartsAt(recipientEmail,
        List.of(Booking.Status.CONFIRMED), now);
    if (upcoming.isEmpty()) yield Optional.empty();
    StringBuilder body = new StringBuilder("Az Ön e-mail címéhez tartozó jövőbeli foglalások:\n\n");
    upcoming.forEach(booking -> body.append(describe(booking)).append("\nKezelés: ").append(manageLink(booking)).append("\n\n"));
    body.append("Ha nem Ön kérte ezt a levelet, hagyja figyelmen kívül.\n");
    yield Optional.of(new EmailMessage("Időpontfoglalásai", body.toString()));
   }
   default -> Optional.empty();
  };
 }

 /** Szakember, szolgáltatás, cím és időpont – a foglalási értesítések is ezt használják. */
 public String describe(Booking booking) {
  var profile = profiles.findById(booking.getProviderProfileId()).orElseThrow();
  var service = services.findById(booking.getServiceId()).orElseThrow();
  return "- Szakember: " + profile.getDisplayName() + "\n- Szolgáltatás: " + service.getName()
      + "\n- Cím: " + profile.getAddress() + "\n- Időpont: " + format(booking.getStartsAt(), booking);
 }

 public String manageLink(Booking booking) {
  return links.linkWithApp("/bookings/manage", EmailLinkSigner.Purpose.BOOKING_MANAGE, booking.getId());
 }

 public String format(OffsetDateTime time, Booking booking) {
  String zone = profiles.findById(booking.getProviderProfileId()).map(p -> p.getTimeZone()).orElse("Europe/Budapest");
  return time.atZoneSameInstant(ZoneId.of(zone)).format(TIME);
 }
}
