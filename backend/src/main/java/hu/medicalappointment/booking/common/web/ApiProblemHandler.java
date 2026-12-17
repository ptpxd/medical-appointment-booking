package hu.medicalappointment.booking.common.web;

import hu.medicalappointment.booking.availability.application.ManageAvailabilityService;
import hu.medicalappointment.booking.availability.domain.AvailabilitySlot;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService;
import hu.medicalappointment.booking.booking.application.CreateBookingService;
import hu.medicalappointment.booking.booking.application.GuestBookingService;
import hu.medicalappointment.booking.booking.application.RescheduleBookingService;
import hu.medicalappointment.booking.common.application.FieldError;
import hu.medicalappointment.booking.provider.application.ManageProviderProfileService;
import hu.medicalappointment.booking.recommendation.application.NearbyRecommendations;
import hu.medicalappointment.booking.review.application.ReviewService;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A REST-kontrollerek egységes hibaválasza (RFC 9457). Csak a {@link RestController}-ekre vonatkozik, és
 * megelőzi a régebbi {@link ApiExceptionHandler}-t, amely így a HTML-kontrollereknél változatlanul működik.
 */
@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiProblemHandler extends ResponseEntityExceptionHandler {
 private static final Logger log = LoggerFactory.getLogger(ApiProblemHandler.class);

 @ExceptionHandler(GuestBookingService.InvalidRequestException.class)
 ResponseEntity<ProblemDetail> invalidBooking(GuestBookingService.InvalidRequestException exception) {
  return validation(exception.getErrors());
 }

 @ExceptionHandler(NearbyRecommendations.InvalidQueryException.class)
 ResponseEntity<ProblemDetail> invalidRecommendationQuery(NearbyRecommendations.InvalidQueryException exception) {
  return validation(exception.getErrors());
 }

 @ExceptionHandler(ReviewService.InvalidReviewException.class)
 ResponseEntity<ProblemDetail> invalidReview(ReviewService.InvalidReviewException exception) {
  return validation(exception.getErrors());
 }

 @ExceptionHandler(IllegalArgumentException.class)
 ResponseEntity<ProblemDetail> illegalArgument(IllegalArgumentException exception) {
  return respond(HttpStatus.BAD_REQUEST, ProblemResponses.VALIDATION, "Érvénytelen kérés",
      "A kérés adatai hiányosak vagy hibásak.");
 }

 @ExceptionHandler(CreateBookingService.ConflictException.class)
 ResponseEntity<ProblemDetail> bookingConflict(CreateBookingService.ConflictException exception) {
  ProblemDetail problem = ProblemResponses.problem(HttpStatus.CONFLICT, ProblemResponses.CONFLICT, "Ütközés",
      exception.getMessage());
  problem.setProperty("alternatives", exception.getAlternatives().stream().map(SlotView::of).toList());
  return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
 }

 @ExceptionHandler({ManageAvailabilityService.ConflictException.class,
     ManageProviderProfileService.IncompleteProfileException.class,
     RescheduleBookingService.NotReschedulableException.class})
 ResponseEntity<ProblemDetail> stateConflict(RuntimeException exception) {
  return respond(HttpStatus.CONFLICT, ProblemResponses.CONFLICT, "Ütközés", exception.getMessage());
 }

 @ExceptionHandler(GuestBookingService.ConfirmationFailedException.class)
 ResponseEntity<ProblemDetail> bookingConfirmationFailed(GuestBookingService.ConfirmationFailedException exception) {
  return respond(HttpStatus.CONFLICT, ProblemResponses.CONFLICT, "Ütközés",
      "A foglalás már nem erősíthető meg: a határidő lejárt, vagy az időpont már nem foglalható.");
 }

 @ExceptionHandler(ReviewService.ConfirmationFailedException.class)
 ResponseEntity<ProblemDetail> reviewConfirmationFailed(ReviewService.ConfirmationFailedException exception) {
  return respond(HttpStatus.CONFLICT, ProblemResponses.CONFLICT, "Ütközés",
      "A vélemény már nem erősíthető meg: a 48 órás határidő lejárt.");
 }

 /** Az adatbázis egyediségi vagy kizárási szabálya egy egyidejű módosítás miatt utasította el a mentést. */
 @ExceptionHandler({DataIntegrityViolationException.class, PessimisticLockingFailureException.class})
 ResponseEntity<ProblemDetail> dataConflict(RuntimeException exception) {
  log.info("Concurrent data conflict: {}", exception.getClass().getSimpleName());
  return respond(HttpStatus.CONFLICT, ProblemResponses.CONFLICT, "Ütközés",
      "Az adatokat közben valaki más módosította. Töltse be újra, és próbálja újra.");
 }

 @ExceptionHandler({GuestBookingService.InvalidLinkException.class, ReviewService.InvalidLinkException.class,
     CancelProviderBookingService.BookingNotFoundException.class, EntityNotFoundException.class})
 ResponseEntity<ProblemDetail> notFound(RuntimeException exception) {
  return respond(HttpStatus.NOT_FOUND, ProblemResponses.NOT_FOUND, "Nem található",
      "A keresett adat nem található, vagy a hivatkozás érvénytelen.");
 }

 @ExceptionHandler(SecurityException.class)
 ResponseEntity<ProblemDetail> forbidden(RuntimeException exception) {
  return respond(HttpStatus.FORBIDDEN, ProblemResponses.FORBIDDEN, "Nincs jogosultság",
      "Ehhez a művelethez nincs jogosultsága.");
 }

 @ExceptionHandler({GuestBookingService.UnavailableException.class, ReviewService.UnavailableException.class})
 ResponseEntity<ProblemDetail> unavailable(RuntimeException exception) {
  return respond(HttpStatus.SERVICE_UNAVAILABLE, ProblemResponses.UNAVAILABLE, "Nem elérhető",
      "Ez a funkció jelenleg nem érhető el.");
 }

 /** Váratlan hiba: a kliens nem kap belső részletet (veremkivonat, lekérdezés), csak a naplóba kerül. */
 @ExceptionHandler(Exception.class)
 ResponseEntity<ProblemDetail> unexpected(Exception exception) {
  log.error("Unexpected API error", exception);
  return respond(HttpStatus.INTERNAL_SERVER_ERROR, ProblemResponses.INTERNAL, "Váratlan hiba",
      "Váratlan hiba történt. Kérjük, próbálja újra később.");
 }

 /** A Spring MVC beépített hibái (hiányzó fejléc, rossz formátum, nem támogatott metódus stb.) magyar szöveggel. */
 @Override
 protected ResponseEntity<Object> handleExceptionInternal(Exception exception, @Nullable Object body,
     HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
  HttpStatus status = HttpStatus.resolve(statusCode.value());
  if (status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;
  ProblemDetail problem = switch (status) {
   case NOT_FOUND -> ProblemResponses.problem(status, ProblemResponses.NOT_FOUND, "Nem található",
       "A keresett adat nem található, vagy a hivatkozás érvénytelen.");
   case FORBIDDEN -> ProblemResponses.problem(status, ProblemResponses.FORBIDDEN, "Nincs jogosultság",
       "Ehhez a művelethez nincs jogosultsága.");
   case CONFLICT -> ProblemResponses.problem(status, ProblemResponses.CONFLICT, "Ütközés",
       "A művelet ütközik a jelenlegi állapottal.");
   case SERVICE_UNAVAILABLE -> ProblemResponses.problem(status, ProblemResponses.UNAVAILABLE, "Nem elérhető",
       "Ez a funkció jelenleg nem érhető el.");
   default -> status.is4xxClientError()
       ? ProblemResponses.problem(status, ProblemResponses.VALIDATION, "Érvénytelen kérés", clientErrorDetail(exception))
       : ProblemResponses.problem(status, ProblemResponses.INTERNAL, "Váratlan hiba",
           "Váratlan hiba történt. Kérjük, próbálja újra később.");
  };
  if (status.is5xxServerError()) log.error("API error {}", status.value(), exception);
  return ResponseEntity.status(status).headers(headers).body(problem);
 }

 private static String clientErrorDetail(Exception exception) {
  if (exception instanceof MissingRequestHeaderException missing) return "Hiányzó fejléc: " + missing.getHeaderName() + ".";
  if (exception instanceof MissingServletRequestParameterException missing) {
   return "Hiányzó paraméter: " + missing.getParameterName() + ".";
  }
  if (exception instanceof MethodArgumentTypeMismatchException mismatch) {
   return "Hibás formátumú érték: " + mismatch.getName() + ".";
  }
  return "A kérés hiányos vagy hibás formátumú.";
 }

 private static ResponseEntity<ProblemDetail> validation(List<FieldError> errors) {
  ProblemDetail problem = ProblemResponses.problem(HttpStatus.BAD_REQUEST, ProblemResponses.VALIDATION,
      "Érvénytelen adatok", errors.getFirst().message());
  problem.setProperty("errors", errors);
  return ResponseEntity.badRequest().body(problem);
 }

 private static ResponseEntity<ProblemDetail> respond(HttpStatus status, URI type, String title, String detail) {
  return ResponseEntity.status(status).body(ProblemResponses.problem(status, type, title, detail));
 }

 /** Alternatív időpont a hibaválaszban; csak a foglaláshoz szükséges adatok. */
 public record SlotView(UUID id, UUID serviceId, OffsetDateTime startsAt, OffsetDateTime endsAt) {
  public static SlotView of(AvailabilitySlot slot) {
   return new SlotView(slot.getId(), slot.getServiceId(), slot.getStartsAt(), slot.getEndsAt());
  }
 }
}
