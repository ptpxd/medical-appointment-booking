package hu.medicalappointment.booking.booking.application;

import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import hu.medicalappointment.booking.common.application.EmailLinkSigner;
import hu.medicalappointment.booking.common.infrastructure.EmailOutbox;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventEntity;
import hu.medicalappointment.booking.common.infrastructure.OutboxEventRepository;
import hu.medicalappointment.booking.provider.infrastructure.ProviderProfileJpaRepository;
import io.micrometer.core.instrument.Counter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import hu.medicalappointment.booking.common.application.FieldError;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Fiók nélküli foglalás: kérés (függő, határidőig foglalja a slotot) → e-mailes megerősítés → kezelés.
 * A zárolási sorrend slot → foglalás, mint a lemondásnál; az e-mail címre tanácsadó zár kerül, hogy
 * a függő foglalások korlátja és az idempotencia párhuzamos kéréseknél is érvényes legyen.
 */
@Service
public class GuestBookingService {
 public static final String CONFIRM_EMAIL = "BOOKING_CONFIRM";
 public static final String MANAGE_EMAIL = "BOOKING_MANAGE";
 public static final String LIST_EMAIL = "BOOKING_LIST";
 public static final String RESCHEDULED_EMAIL = "BOOKING_RESCHEDULED";
 static final int MAX_PENDING_PER_EMAIL = 3;
 private static final Pattern EMAIL = Pattern.compile("^[^@\\s]{1,64}@[^@\\s]+\\.[^@\\s]+$");

 private final boolean enabled;
 private final int holdMinutes;
 private final EmailLinkSigner links;
 private final BookingJpaRepository bookings;
 private final AvailabilitySlotJpaRepository slots;
 private final ProviderProfileJpaRepository profiles;
 private final BookingSlotRelease slotRelease;
 private final OutboxEventRepository events;
 private final EmailOutbox emails;
 private final JdbcTemplate jdbc;
 private final Counter conflicts;
 private final SlotAlternatives slotAlternatives;

 public GuestBookingService(@Value("${booking.guest-bookings.enabled:false}") boolean enabled,
     @Value("${booking.guest-bookings.hold-minutes:30}") int holdMinutes, EmailLinkSigner links,
     BookingJpaRepository bookings, AvailabilitySlotJpaRepository slots, ProviderProfileJpaRepository profiles,
     BookingSlotRelease slotRelease, OutboxEventRepository events, EmailOutbox emails, JdbcTemplate jdbc,
     @Qualifier("bookingConflictMeter") Counter conflicts,
     @Value("${booking.mail.host:}") String mailHost, @Value("${booking.mail.from:}") String mailFrom, SlotAlternatives slotAlternatives) {
  // Levélküldés nélkül a foglalás nem erősíthető meg: bekapcsolt funkciónál ez indítási hiba, nem csendes lejárat.
  if (enabled && (mailHost.isBlank() || mailFrom.isBlank())) {
   throw new IllegalStateException("booking.mail.host and booking.mail.from are required when guest bookings are enabled");
  }
  this.enabled = enabled;
  this.holdMinutes = holdMinutes;
  this.links = links;
  this.bookings = bookings;
  this.slots = slots;
  this.profiles = profiles;
  this.slotRelease = slotRelease;
  this.events = events;
  this.emails = emails;
  this.jdbc = jdbc;
  this.conflicts = conflicts;
  this.slotAlternatives = slotAlternatives;
 }

 /** Online foglalás csak bekapcsolt funkcióval és érvényes hivatkozás-aláírással indítható. */
 public boolean isAvailable() {
  return enabled && links.isConfigured();
 }

 public int holdMinutes() { return holdMinutes; }

 public static String normalizeEmail(String email) {
  return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
 }

 @Transactional
 public Booking request(UUID slotId, UUID idempotencyKey, String guestName, String guestEmail, boolean privacyAccepted) {
  if (!isAvailable()) throw new UnavailableException();
  String name = guestName == null ? "" : guestName.strip();
  String email = normalizeEmail(guestEmail);
  var errors = new ArrayList<FieldError>();
  if (name.isEmpty() || name.length() > 120) errors.add(new FieldError("guestName", "Adja meg a nevét (legfeljebb 120 karakter)."));
  if (email.length() > 254 || !EMAIL.matcher(email).matches()) errors.add(new FieldError("guestEmail", "Adjon meg érvényes e-mail címet."));
  if (!privacyAccepted) errors.add(new FieldError("privacyAccepted", "A foglaláshoz el kell fogadnia az adatkezelési tájékoztatót."));
  if (slotId == null) errors.add(new FieldError("availabilitySlotId", "Válasszon időpontot."));
  if (idempotencyKey == null) errors.add(new FieldError("idempotencyKey", "Hiányzik a kérés azonosítója."));
  if (!errors.isEmpty()) throw new InvalidRequestException(errors);

  jdbc.query("SELECT pg_advisory_xact_lock(hashtext(?))", rs -> {}, "guest-booking:" + email);
  String payloadHash = CreateBookingService.hash(slotId + "\n" + name + "\n" + email);
  var replay = bookings.findByGuestEmailAndIdempotencyKey(email, idempotencyKey);
  if (replay.isPresent()) {
   if (!payloadHash.equals(replay.get().getPayloadHash())) {
    throw conflict(new CreateBookingService.ConflictException("Ez a kérésazonosító már egy eltérő kéréshez tartozik.", List.of()));
   }
   return replay.get();
  }
  if (bookings.countByGuestEmailAndStatus(email, Booking.Status.PENDING_CONFIRMATION) >= MAX_PENDING_PER_EMAIL) {
   throw new InvalidRequestException("guestEmail", "Ezzel az e-mail címmel már több megerősítetlen foglalás van. Előbb erősítse meg vagy várja meg a lejáratukat.");
  }

  var slot = slots.findForUpdate(slotId).orElseThrow(() -> new InvalidRequestException("availabilitySlotId", "A kiválasztott időpont nem található."));
  profiles.findForUpdate(slot.getProviderProfileId()).orElseThrow();
  OffsetDateTime now = OffsetDateTime.now();
  if (slot.getStatus() != AvailabilitySlot.Status.OPEN || !slotRelease.isBookable(slot, now)) {
   throw conflict(new CreateBookingService.ConflictException("Ez az időpont már nem foglalható.",
       slotAlternatives.find(slot.getProviderProfileId(), slot.getServiceId(), slotId, now, SlotAlternatives.CONFLICT_LIMIT)));
  }
  slot.setStatus(AvailabilitySlot.Status.BOOKED);
  var booking = Booking.guestRequest(UUID.randomUUID(), name, email, slot.getProviderProfileId(), slot.getServiceId(),
      slotId, slot.getStartsAt(), slot.getEndsAt(), idempotencyKey, payloadHash, now, now.plusMinutes(holdMinutes));
  bookings.saveAndFlush(booking);
  emails.enqueue(CONFIRM_EMAIL, booking.getId(), email);
  return booking;
 }

 /** Megerősítő hivatkozással érkező foglalás; csak határidőn belül és továbbra is foglalható időpontra. */
 @Transactional(noRollbackFor = ConfirmationFailedException.class)
 public Booking confirm(UUID bookingId, String token) {
  if (!links.verify(EmailLinkSigner.Purpose.BOOKING_CONFIRM, bookingId, token)) throw new InvalidLinkException();
  UUID slotId = bookings.findSlotId(bookingId).orElseThrow(InvalidLinkException::new);
  var slot = slots.findForUpdate(slotId).orElseThrow(InvalidLinkException::new);
  var booking = bookings.findForUpdate(bookingId).orElseThrow(InvalidLinkException::new);
  if (!booking.isGuest()) throw new InvalidLinkException();
  if (booking.getStatus() == Booking.Status.CONFIRMED) return booking;
  OffsetDateTime now = OffsetDateTime.now();
  if (booking.getStatus() != Booking.Status.PENDING_CONFIRMATION) throw new ConfirmationFailedException(booking);
  if (!booking.awaitsConfirmation(now) || !slotRelease.isBookable(slot, now)) {
   booking.expire();
   slotRelease.release(slot, now);
   throw new ConfirmationFailedException(booking);
  }
  booking.confirm(now);
  events.save(new OutboxEventEntity(UUID.randomUUID(), "Booking", booking.getId().toString(), "BookingConfirmed",
      "{\"bookingId\":\"" + booking.getId() + "\"}"));
  emails.enqueue(MANAGE_EMAIL, booking.getId(), booking.getGuestEmail());
  return booking;
 }

 /** Kezelő hivatkozás ellenőrzése; hamis vagy idegen hivatkozásra ugyanaz a hiba, mint nem létező foglalásra. */
 @Transactional(readOnly = true)
 public Booking findForManagement(UUID bookingId, String token) {
  if (!links.verify(EmailLinkSigner.Purpose.BOOKING_MANAGE, bookingId, token)) throw new InvalidLinkException();
  return bookings.findById(bookingId).filter(Booking::isGuest).orElseThrow(InvalidLinkException::new);
 }

 /** Megerősítő hivatkozás ellenőrzése a megerősítő oldal megjelenítéséhez (állapotváltozás nélkül). */
 @Transactional(readOnly = true)
 public Booking findForConfirmation(UUID bookingId, String token) {
  if (!links.verify(EmailLinkSigner.Purpose.BOOKING_CONFIRM, bookingId, token)) throw new InvalidLinkException();
  return bookings.findById(bookingId).filter(Booking::isGuest).orElseThrow(InvalidLinkException::new);
 }

 public String manageToken(UUID bookingId) {
  return links.token(EmailLinkSigner.Purpose.BOOKING_MANAGE, bookingId);
 }

 /** Kezelő hivatkozások kérése. A hívó mindig ugyanazt a választ adja; levél csak meglévő foglalásnál megy ki. */
 @Transactional
 public void requestManageLinks(String email) {
  if (!isAvailable()) throw new UnavailableException();
  String normalized = normalizeEmail(email);
  if (normalized.length() > 254 || !EMAIL.matcher(normalized).matches()) return;
  boolean hasBookings = !bookings.findByGuestEmailAndStatusInAndStartsAtAfterOrderByStartsAt(normalized,
      List.of(Booking.Status.CONFIRMED), OffsetDateTime.now()).isEmpty();
  if (hasBookings) emails.enqueue(LIST_EMAIL, null, normalized);
 }

 private CreateBookingService.ConflictException conflict(CreateBookingService.ConflictException exception) {
  conflicts.increment();
  return exception;
 }

 public static class UnavailableException extends RuntimeException {}

 public static class InvalidLinkException extends RuntimeException {}

 /** Magyar, felhasználónak szóló hibaüzenettel; az üzenet az első mezőhiba szövege. */
 public static class InvalidRequestException extends RuntimeException {
  private final transient List<FieldError> errors;
  public InvalidRequestException(String message) { this(List.of(new FieldError(null, message))); }
  public InvalidRequestException(String field, String message) { this(List.of(new FieldError(field, message))); }
  public InvalidRequestException(List<FieldError> errors) {
   super(errors.getFirst().message());
   this.errors = List.copyOf(errors);
  }
  public List<FieldError> getErrors() { return errors; }
 }

 public static class ConfirmationFailedException extends RuntimeException {
  private final transient Booking booking;
  ConfirmationFailedException(Booking booking) { super("Booking can no longer be confirmed"); this.booking = booking; }
  public Booking getBooking() { return booking; }
 }
}
