package hu.medicalappointment.booking.common.web;

import hu.medicalappointment.booking.booking.application.CreateBookingService.ConflictException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {
 @ExceptionHandler(ConflictException.class)
 ResponseEntity<Map<String,Object>> conflict(ConflictException e){
  return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",e.getMessage(),"alternatives",e.getAlternatives()));
 }
 @ExceptionHandler(IllegalArgumentException.class)
 ResponseEntity<String> badRequest(IllegalArgumentException e){return ResponseEntity.badRequest().body(e.getMessage());}
}