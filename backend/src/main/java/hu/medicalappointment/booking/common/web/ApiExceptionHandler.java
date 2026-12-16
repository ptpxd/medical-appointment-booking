package hu.medicalappointment.booking.common.web;

import hu.medicalappointment.booking.booking.application.CreateBookingService.ConflictException;
import hu.medicalappointment.booking.availability.application.ManageAvailabilityService;
import hu.medicalappointment.booking.booking.application.CancelProviderBookingService.BookingNotFoundException;
import hu.medicalappointment.booking.provider.application.ManageProviderProfileService.IncompleteProfileException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {
 @ExceptionHandler(ConflictException.class)
 ResponseEntity<Map<String,Object>> conflict(ConflictException e){
  return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",e.getMessage(),"alternatives",e.getAlternatives()));
 }
 @ExceptionHandler(IllegalArgumentException.class)
 ResponseEntity<String> badRequest(IllegalArgumentException e){return ResponseEntity.badRequest().body(e.getMessage());}

 @ExceptionHandler(ManageAvailabilityService.ConflictException.class)
 ResponseEntity<Map<String,String>> availabilityConflict(ManageAvailabilityService.ConflictException e){
  return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",e.getMessage()));
 }

 @ExceptionHandler(SecurityException.class)
 void forbidden(SecurityException e, HttpServletRequest request, HttpServletResponse response) throws IOException {
  if (request.getServletPath().startsWith("/api/")) {
   response.setStatus(HttpStatus.FORBIDDEN.value());
  } else {
   response.sendError(HttpStatus.FORBIDDEN.value());
  }
 }

 @ExceptionHandler(BookingNotFoundException.class)
 ResponseEntity<Void> bookingNotFound(BookingNotFoundException e){return ResponseEntity.notFound().build();}

 @ExceptionHandler(EntityNotFoundException.class)
 ResponseEntity<Void> entityNotFound(EntityNotFoundException e){return ResponseEntity.notFound().build();}

 @ExceptionHandler(IncompleteProfileException.class)
 ResponseEntity<Map<String,String>> incompleteProfile(IncompleteProfileException e){
  return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",e.getMessage()));
 }
}