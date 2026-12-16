package hu.medicalappointment.booking.provider.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.support.RequestContextUtils;

/** A méretkorlátot túllépő feltöltés még a kontroller előtt elakad; itt kap érthető üzenetet. */
@ControllerAdvice
public class UploadLimitAdvice {
 @ExceptionHandler(MaxUploadSizeExceededException.class)
 public String tooLarge(HttpServletRequest request) {
  RequestContextUtils.getOutputFlashMap(request).put("errorMessage", "A kép legfeljebb 5 MB lehet.");
  return "redirect:/provider/photos";
 }
}
