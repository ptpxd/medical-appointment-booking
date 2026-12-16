package hu.medicalappointment.booking.booking.application;

import hu.medicalappointment.booking.availability.infrastructure.AvailabilitySlotJpaRepository;
import hu.medicalappointment.booking.booking.domain.Booking;
import hu.medicalappointment.booking.booking.infrastructure.BookingJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.util.UUID;

/** A határidőn belül meg nem erősített vendégfoglalások lezárása; a slot újra foglalható lesz. */
@Component
@ConditionalOnProperty(name = "booking.guest-bookings.enabled", havingValue = "true")
public class PendingBookingExpiry {
 private static final Logger log = LoggerFactory.getLogger(PendingBookingExpiry.class);
 private final BookingJpaRepository bookings;
 private final AvailabilitySlotJpaRepository slots;
 private final BookingSlotRelease slotRelease;
 private final TransactionTemplate transactions;

 public PendingBookingExpiry(BookingJpaRepository bookings, AvailabilitySlotJpaRepository slots,
     BookingSlotRelease slotRelease, TransactionTemplate transactions) {
  this.bookings = bookings;
  this.slots = slots;
  this.slotRelease = slotRelease;
  this.transactions = transactions;
 }

 @Scheduled(fixedDelayString = "${booking.guest-bookings.expiry-delay-ms:30000}",
     initialDelayString = "${booking.guest-bookings.expiry-initial-delay-ms:10000}")
 public void expireOverdue() {
  for (UUID id : bookings.findExpiredPendingIds()) {
   try {
    transactions.executeWithoutResult(status -> expire(id));
   } catch (RuntimeException exception) {
    log.warn("Pending booking {} could not be expired ({})", id, exception.getClass().getSimpleName());
   }
  }
 }

 /** Zárolási sorrend: slot → foglalás, mint a lemondásnál és a megerősítésnél. */
 void expire(UUID bookingId) {
  UUID slotId = bookings.findSlotId(bookingId).orElse(null);
  if (slotId == null) return;
  var slot = slots.findForUpdate(slotId).orElseThrow();
  var booking = bookings.findForUpdate(bookingId).orElseThrow();
  OffsetDateTime now = OffsetDateTime.now();
  if (booking.getStatus() != Booking.Status.PENDING_CONFIRMATION || booking.awaitsConfirmation(now)) return;
  booking.expire();
  slotRelease.release(slot, now);
 }
}
