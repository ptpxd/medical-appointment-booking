package hu.medicalappointment.booking.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class NavigationModel {
 @ModelAttribute("navigation")
 public Navigation navigation(HttpServletRequest request) {
  return from(request);
 }

 public static Navigation from(HttpServletRequest request) {
  return new Navigation(request.getUserPrincipal() != null,
      request.isUserInRole("PATIENT"), request.isUserInRole("PROVIDER"), request.isUserInRole("OPERATOR"));
 }

 public record Navigation(boolean authenticated, boolean patient, boolean provider, boolean operator) {}
}
